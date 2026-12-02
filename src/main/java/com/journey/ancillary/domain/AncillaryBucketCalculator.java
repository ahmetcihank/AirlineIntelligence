package com.journey.ancillary.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

/**
 * Computes the ancillary bucket table from a raw event stream, in memory.
 *
 * <p>This is the <strong>reference implementation</strong> of the metric. The
 * {@code ancillary_daily_bucket} materialized view is a second expression of exactly these rules in
 * SQL, and {@code AncillaryBucketViewParityTest} asserts that the two produce identical rows for
 * the same events. That test is the only practical way to catch a logic error in the view, so the
 * stages below deliberately mirror the view's CTEs one for one — keep them in step.
 *
 * <p>Day boundaries are UTC, matching the {@code AT TIME ZONE 'UTC'} casts in the view.
 *
 * <p>The class is stateless and carries no {@code Clock}: it derives everything from the events it
 * is handed, so it behaves identically whenever it runs.
 */
public class AncillaryBucketCalculator {

	/** UTC day boundary, as in the view. An airline-local calendar would change this one constant. */
	private static final ZoneOffset BUCKET_ZONE = ZoneOffset.UTC;

	private final JourneyOutcomeClassifier classifier = new JourneyOutcomeClassifier();

	/**
	 * Without fare data or a tracking boundary: no booking is excluded from the denominator and
	 * nothing is ever classified as INCLUDED_IN_FARE or UNTRACKED.
	 */
	public List<AncillaryBucket> calculate(Collection<JourneyEvent> events) {
		return calculate(events, FareFamilyCatalog.empty(), Instant.EPOCH);
	}

	public List<AncillaryBucket> calculate(Collection<JourneyEvent> events, FareFamilyCatalog catalog,
			Instant trackingSince) {

		if (events == null || events.isEmpty()) {
			return List.of();
		}

		List<JourneyEvent> stream = deduplicate(events);

		Map<String, ResolvedFlight> flightByJourney = resolveFlights(stream);
		Map<String, SalesChannel> channelByJourney = resolveChannels(stream);
		Map<String, Instant> bookedAtByJourney = resolveBookings(stream);
		Map<String, Map<NetBasketKey, Long>> netBasketByJourney =
				resolveNetBaskets(stream, bookedAtByJourney);

		List<BookingFact> bookingFacts = bookingFacts(bookedAtByJourney, flightByJourney, channelByJourney);
		List<SearchFact> searchFacts = searchFacts(stream);
		List<BasketFact> basketFacts = basketFacts(stream, flightByJourney, channelByJourney);
		Map<String, Map<ProductType, AncillaryOutcome>> outcomesByJourney =
				classifyJourneys(stream, bookedAtByJourney, catalog, trackingSince);

		return assemble(bookingFacts, searchFacts, basketFacts, netBasketByJourney, outcomesByJourney);
	}

	/**
	 * Labels every booked journey's relationship with each product. Done per journey rather than
	 * per bucket because an outcome is a property of the journey; the bucket only counts them.
	 */
	private Map<String, Map<ProductType, AncillaryOutcome>> classifyJourneys(List<JourneyEvent> stream,
			Map<String, Instant> bookedAtByJourney, FareFamilyCatalog catalog, Instant trackingSince) {

		Map<String, List<JourneyEvent>> byJourney = new HashMap<>();
		for (JourneyEvent event : stream) {
			if (bookedAtByJourney.containsKey(event.journeyId())) {
				byJourney.computeIfAbsent(event.journeyId(), key -> new ArrayList<>()).add(event);
			}
		}

		Map<String, Map<ProductType, AncillaryOutcome>> outcomes = new HashMap<>();
		byJourney.forEach((journeyId, journeyEvents) ->
				outcomes.put(journeyId, classifier.classify(journeyEvents, catalog, trackingSince)));
		return outcomes;
	}

	// --- Stage 1: events ------------------------------------------------------------------------

	/**
	 * Mirrors {@code SELECT DISTINCT ON (event_id) ... ORDER BY event_id, seq}: a replayed event is
	 * counted once, and the earliest copy wins. Ordering by {@code occurredAt} stands in for the
	 * history table's {@code seq}; the two agree whenever events are appended in the order they
	 * occurred, which is the case for every path that writes history today.
	 */
	private List<JourneyEvent> deduplicate(Collection<JourneyEvent> events) {
		List<JourneyEvent> sorted = new ArrayList<>(events);
		sorted.sort(Comparator.comparing(JourneyEvent::occurredAt));

		Map<String, JourneyEvent> byEventId = new LinkedHashMap<>();
		for (JourneyEvent event : sorted) {
			byEventId.putIfAbsent(event.eventId(), event);
		}
		return List.copyOf(byEventId.values());
	}

	// --- Stage 2: journey_flight ----------------------------------------------------------------

	/**
	 * The flight a journey's bookings and basket activity belong to. A booking's own flight always
	 * wins over a search, so a journey that shopped LHR-IST and then booked LHR-AMS credits only
	 * LHR-AMS; a journey that never booked falls back to its latest search so that its searches and
	 * basket events still land on a route.
	 */
	private Map<String, ResolvedFlight> resolveFlights(List<JourneyEvent> stream) {
		Map<String, FlightCandidate> best = new HashMap<>();

		for (int index = 0; index < stream.size(); index++) {
			JourneyEvent event = stream.get(index);
			if (event.type() != JourneyEventType.BOOKING_CREATED
					&& event.type() != JourneyEventType.FLIGHT_SEARCHED) {
				continue;
			}
			FlightContext flight = event.optionalFlightContext().orElse(null);
			if (!isComplete(flight)) {
				continue;
			}
			// Rank 0 beats rank 1 outright; within a rank the most recent event wins.
			int rank = event.type() == JourneyEventType.BOOKING_CREATED ? 0 : 1;
			FlightCandidate candidate = new FlightCandidate(rank, event.occurredAt(), index,
					new ResolvedFlight(flight.routeKey(), flight.departureDate()));
			best.merge(event.journeyId(), candidate,
					(existing, incoming) -> incoming.beats(existing) ? incoming : existing);
		}

		Map<String, ResolvedFlight> resolved = new HashMap<>();
		best.forEach((journeyId, candidate) -> resolved.put(journeyId, candidate.flight()));
		return resolved;
	}

	/** Last known sales channel of the journey, regardless of which event carried it. */
	private Map<String, SalesChannel> resolveChannels(List<JourneyEvent> stream) {
		Map<String, ChannelCandidate> best = new HashMap<>();

		for (int index = 0; index < stream.size(); index++) {
			JourneyEvent event = stream.get(index);
			SalesChannel channel = event.optionalChannelContext()
					.map(ChannelContext::salesChannel)
					.orElse(null);
			if (channel == null) {
				continue;
			}
			ChannelCandidate candidate = new ChannelCandidate(event.occurredAt(), index, channel);
			best.merge(event.journeyId(), candidate,
					(existing, incoming) -> incoming.beats(existing) ? incoming : existing);
		}

		Map<String, SalesChannel> resolved = new HashMap<>();
		best.forEach((journeyId, candidate) -> resolved.put(journeyId, candidate.channel()));
		return resolved;
	}

	// --- Stage 3: booking + net_basket ----------------------------------------------------------

	/** First booking instant per journey; a journey is expected to book at most once. */
	private Map<String, Instant> resolveBookings(List<JourneyEvent> stream) {
		Map<String, Instant> bookedAt = new HashMap<>();
		for (JourneyEvent event : stream) {
			if (event.type() == JourneyEventType.BOOKING_CREATED) {
				bookedAt.merge(event.journeyId(), event.occurredAt(),
						(existing, incoming) -> incoming.isBefore(existing) ? incoming : existing);
			}
		}
		return bookedAt;
	}

	/**
	 * What each booked journey actually carried to checkout: adds minus removes per product, up to
	 * and including the booking instant. Products added and then removed net to zero and are
	 * dropped, so they are not attaches. Anything bought after the booking is a different metric and
	 * is excluded here.
	 */
	private Map<String, Map<NetBasketKey, Long>> resolveNetBaskets(List<JourneyEvent> stream,
			Map<String, Instant> bookedAtByJourney) {

		Map<String, Map<NetBasketKey, Long>> running = new HashMap<>();

		for (JourneyEvent event : stream) {
			int delta = basketDelta(event.type());
			if (delta == 0) {
				continue;
			}
			Instant bookedAt = bookedAtByJourney.get(event.journeyId());
			if (bookedAt == null || event.occurredAt().isAfter(bookedAt)) {
				continue;
			}
			ProductContext product = event.optionalProductContext().orElse(null);
			if (product == null || product.productType() == null) {
				continue;
			}
			running.computeIfAbsent(event.journeyId(), key -> new LinkedHashMap<>())
					.merge(new NetBasketKey(product.productId(), product.productType()), (long) delta, Long::sum);
		}

		Map<String, Map<NetBasketKey, Long>> netBaskets = new HashMap<>();
		running.forEach((journeyId, quantities) -> {
			Map<NetBasketKey, Long> positive = new LinkedHashMap<>();
			quantities.forEach((key, quantity) -> {
				if (quantity > 0) {
					positive.put(key, quantity);
				}
			});
			if (!positive.isEmpty()) {
				netBaskets.put(journeyId, positive);
			}
		});
		return netBaskets;
	}

	private int basketDelta(JourneyEventType type) {
		return switch (type) {
			case PRODUCT_ADDED_TO_BASKET -> 1;
			case PRODUCT_REMOVED_FROM_BASKET -> -1;
			default -> 0;
		};
	}

	// --- Stage 4: the three fact streams --------------------------------------------------------

	/** DTD is measured at the booking instant: how many days before departure the sale happened. */
	private List<BookingFact> bookingFacts(Map<String, Instant> bookedAtByJourney,
			Map<String, ResolvedFlight> flightByJourney, Map<String, SalesChannel> channelByJourney) {

		List<BookingFact> facts = new ArrayList<>();
		bookedAtByJourney.forEach((journeyId, bookedAt) -> {
			ResolvedFlight flight = flightByJourney.get(journeyId);
			if (flight == null) {
				return;
			}
			LocalDate bucketDate = day(bookedAt);
			facts.add(new BookingFact(journeyId,
					new BucketKey(flight.route(), daysToDeparture(flight.departureDate(), bucketDate),
							bucketDate, channelOrUnknown(channelByJourney.get(journeyId)))));
		});
		return facts;
	}

	/**
	 * Searches are bucketed at their own instant and by the channel the search itself carried, not
	 * by the journey's last known channel: a search is a standalone demand signal rather than part
	 * of a booking.
	 */
	private List<SearchFact> searchFacts(List<JourneyEvent> stream) {
		List<SearchFact> facts = new ArrayList<>();
		for (JourneyEvent event : stream) {
			if (event.type() != JourneyEventType.FLIGHT_SEARCHED) {
				continue;
			}
			FlightContext flight = event.optionalFlightContext().orElse(null);
			if (!isComplete(flight)) {
				continue;
			}
			SalesChannel channel = event.optionalChannelContext()
					.map(ChannelContext::salesChannel)
					.orElse(null);
			LocalDate bucketDate = day(event.occurredAt());
			facts.add(new SearchFact(new BucketKey(flight.routeKey(),
					daysToDeparture(flight.departureDate(), bucketDate), bucketDate,
					channelOrUnknown(channel))));
		}
		return facts;
	}

	/**
	 * Basket events are placed on the journey's resolved flight rather than on any flight context
	 * they may carry themselves, so that every row of a journey shares one route — otherwise a
	 * journey could contribute basket activity to a route it never booked.
	 */
	private List<BasketFact> basketFacts(List<JourneyEvent> stream,
			Map<String, ResolvedFlight> flightByJourney, Map<String, SalesChannel> channelByJourney) {

		List<BasketFact> facts = new ArrayList<>();
		for (JourneyEvent event : stream) {
			if (basketDelta(event.type()) == 0) {
				continue;
			}
			ResolvedFlight flight = flightByJourney.get(event.journeyId());
			if (flight == null) {
				continue;
			}
			ProductContext product = event.optionalProductContext().orElse(null);
			if (product == null || product.productType() == null) {
				// Matches the view's "AND e.product_type IS NOT NULL". Dropping the event rather
				// than carrying a null product type matters for the grain, not just the counts: a
				// typeless basket event must not conjure a bucket the view has no row for.
				continue;
			}
			LocalDate bucketDate = day(event.occurredAt());
			facts.add(new BasketFact(
					new BucketKey(flight.route(), daysToDeparture(flight.departureDate(), bucketDate),
							bucketDate, channelOrUnknown(channelByJourney.get(event.journeyId()))),
					event.type(), product.productType(), product.price(), product.currency()));
		}
		return facts;
	}

	// --- Stage 5: the bucket --------------------------------------------------------------------

	private List<AncillaryBucket> assemble(List<BookingFact> bookingFacts, List<SearchFact> searchFacts,
			List<BasketFact> basketFacts, Map<String, Map<NetBasketKey, Long>> netBasketByJourney,
			Map<String, Map<ProductType, AncillaryOutcome>> outcomesByJourney) {

		Set<BucketKey> grain = new LinkedHashSet<>();
		bookingFacts.forEach(fact -> grain.add(fact.key()));
		searchFacts.forEach(fact -> grain.add(fact.key()));
		basketFacts.forEach(fact -> grain.add(fact.key()));

		Map<BucketKey, Long> searchesByKey = new HashMap<>();
		searchFacts.forEach(fact -> searchesByKey.merge(fact.key(), 1L, Long::sum));

		// A LinkedHashSet, not a list: the view counts DISTINCT journeys, and a journey that
		// somehow produced two booking facts must still count once.
		Map<BucketKey, Set<String>> bookedJourneysByKey = new HashMap<>();
		bookingFacts.forEach(fact -> bookedJourneysByKey
				.computeIfAbsent(fact.key(), key -> new LinkedHashSet<>())
				.add(fact.journeyId()));

		Map<BucketKey, List<BasketFact>> basketByKey = new HashMap<>();
		basketFacts.forEach(fact -> basketByKey
				.computeIfAbsent(fact.key(), key -> new ArrayList<>())
				.add(fact));

		List<AncillaryBucket> buckets = new ArrayList<>();
		for (BucketKey key : grain) {
			long searches = searchesByKey.getOrDefault(key, 0L);
			Set<String> bookedJourneys = bookedJourneysByKey.getOrDefault(key, Set.of());
			List<BasketFact> baskets = basketByKey.getOrDefault(key, List.of());

			// The cross join with the full product-type list: every bucket reports every product
			// type, so a product type that is never attached on a route reads as a zero rather
			// than as a missing row the client has to infer.
			for (ProductType productType : ProductType.values()) {
				buckets.add(bucket(key, productType, searches, bookedJourneys, baskets, netBasketByJourney,
						outcomesByJourney));
			}
		}
		return List.copyOf(buckets);
	}

	private AncillaryBucket bucket(BucketKey key, ProductType productType, long searches,
			Set<String> bookedJourneys, List<BasketFact> baskets,
			Map<String, Map<NetBasketKey, Long>> netBasketByJourney,
			Map<String, Map<ProductType, AncillaryOutcome>> outcomesByJourney) {

		long attachedBookings = 0;
		long attachedUnits = 0;
		Map<AncillaryOutcome, Long> outcomeTally = new EnumMap<>(AncillaryOutcome.class);
		for (String journeyId : bookedJourneys) {
			AncillaryOutcome outcome = outcomesByJourney
					.getOrDefault(journeyId, Map.of())
					.get(productType);
			if (outcome != null) {
				outcomeTally.merge(outcome, 1L, Long::sum);
			}
			long units = 0;
			for (Map.Entry<NetBasketKey, Long> entry
					: netBasketByJourney.getOrDefault(journeyId, Map.of()).entrySet()) {
				if (entry.getKey().productType() == productType) {
					units += entry.getValue();
				}
			}
			if (units > 0) {
				attachedBookings++;
				attachedUnits += units;
			}
		}

		long adds = 0;
		long removes = 0;
		BigDecimal priceSum = BigDecimal.ZERO;
		long pricedAdds = 0;
		Map<String, Long> currencyCounts = new LinkedHashMap<>();

		for (BasketFact fact : baskets) {
			if (fact.productType() != productType) {
				continue;
			}
			if (fact.eventType() == JourneyEventType.PRODUCT_REMOVED_FROM_BASKET) {
				removes++;
				continue;
			}
			adds++;
			if (fact.price() != null) {
				priceSum = priceSum.add(fact.price());
				pricedAdds++;
			}
			if (fact.currency() != null) {
				currencyCounts.merge(fact.currency(), 1L, Long::sum);
			}
		}

		return new AncillaryBucket(key.route(), key.dtd(), DtdBand.of(key.dtd()), key.bucketDate(),
				productType, key.salesChannel(), searches, bookedJourneys.size(), attachedBookings,
				attachedUnits, OutcomeCounts.of(outcomeTally), adds, removes,
				averagePrice(priceSum, pricedAdds), dominantCurrency(currencyCounts));
	}

	/** Matches the view's {@code ROUND(AVG(price), 2)}; null when nothing was added here. */
	private BigDecimal averagePrice(BigDecimal sum, long count) {
		if (count == 0) {
			return null;
		}
		return sum.divide(BigDecimal.valueOf(count), 12, RoundingMode.HALF_UP)
				.setScale(2, RoundingMode.HALF_UP);
	}

	/**
	 * A bucket is assumed to be single-currency. A mixed one reports its most common currency; the
	 * alphabetically first wins a tie, purely so the answer is stable across runs.
	 */
	private String dominantCurrency(Map<String, Long> counts) {
		return counts.entrySet().stream()
				.sorted(Map.Entry.<String, Long>comparingByValue().reversed()
						.thenComparing(Map.Entry.comparingByKey()))
				.map(Map.Entry::getKey)
				.findFirst()
				.orElse(null);
	}

	// --- Helpers --------------------------------------------------------------------------------

	private boolean isComplete(FlightContext flight) {
		return flight != null && flight.origin() != null && flight.destination() != null
				&& flight.departureDate() != null;
	}

	private LocalDate day(Instant instant) {
		return instant.atZone(BUCKET_ZONE).toLocalDate();
	}

	private int daysToDeparture(LocalDate departureDate, LocalDate bucketDate) {
		return (int) (departureDate.toEpochDay() - bucketDate.toEpochDay());
	}

	private SalesChannel channelOrUnknown(SalesChannel channel) {
		return channel == null ? SalesChannel.UNKNOWN : channel;
	}

	// --- Internal value types -------------------------------------------------------------------

	/** The view's grain, and the join key of every fact stream. */
	private record BucketKey(String route, int dtd, LocalDate bucketDate, SalesChannel salesChannel) {
	}

	private record ResolvedFlight(String route, LocalDate departureDate) {
	}

	private record NetBasketKey(String productId, ProductType productType) {
	}

	private record BookingFact(String journeyId, BucketKey key) {
	}

	private record SearchFact(BucketKey key) {
	}

	private record BasketFact(BucketKey key, JourneyEventType eventType, ProductType productType,
			BigDecimal price, String currency) {
	}

	private record FlightCandidate(int rank, Instant occurredAt, int index, ResolvedFlight flight) {

		boolean beats(FlightCandidate other) {
			if (rank != other.rank) {
				return rank < other.rank;
			}
			if (!occurredAt.equals(other.occurredAt)) {
				return occurredAt.isAfter(other.occurredAt);
			}
			return index > other.index;
		}
	}

	private record ChannelCandidate(Instant occurredAt, int index, SalesChannel channel) {

		boolean beats(ChannelCandidate other) {
			if (!occurredAt.equals(other.occurredAt)) {
				return occurredAt.isAfter(other.occurredAt);
			}
			return index > other.index;
		}
	}
}
