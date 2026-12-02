package com.journey.ancillary.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.AttachRateCell;
import com.journey.ancillary.domain.DtdBand;
import com.journey.ancillary.domain.LeakageCell;
import com.journey.ancillary.domain.OutcomeCounts;
import com.journey.ancillary.domain.PeerGroup;
import com.journey.ancillary.domain.PeerGroupMode;
import com.journey.ancillary.domain.PeerGroupResolver;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns attach rates into money and a reason.
 *
 * <p>The question a rate cannot answer is "compared to what". The baseline here is the median
 * attach rate of comparable routes at the same point in the booking curve — comparable because
 * attach rate varies enormously with days-to-departure, and median rather than mean because the
 * outlier is the thing being hunted and a mean lets it drag the baseline towards itself.
 *
 * <p>Computed in Java rather than SQL: the peer group and the window change per request while the
 * bucket view is fixed, so pushing this down would mean a query per question and a second
 * implementation for the in-memory profile.
 */
@Service
public class LeakageService {

	private final AttachRateService attachRateService;
	private final PeerGroupResolver peerGroupResolver;

	public LeakageService(AttachRateService attachRateService, PeerGroupResolver peerGroupResolver) {
		this.attachRateService = attachRateService;
		this.peerGroupResolver = peerGroupResolver;
	}

	@Transactional(readOnly = true)
	public LeakageReport leakage(LeakageQuery query) {
		if (query == null) {
			throw new IllegalArgumentException("query cannot be null");
		}

		AttachRateReport attachRates = attachRateService.attachRate(query.toAttachRateQuery());

		// Indexed by band and product so a cell's peers are one lookup away.
		Map<SliceKey, List<AttachRateCell>> slices = new LinkedHashMap<>();
		Set<String> routes = new LinkedHashSet<>();
		for (AttachRateCell cell : attachRates.cells()) {
			slices.computeIfAbsent(new SliceKey(cell.dtdBand(), cell.productType()),
					key -> new ArrayList<>()).add(cell);
			routes.add(cell.route());
		}

		List<LeakageCell> cells = new ArrayList<>();
		PeerGroupMode reportMode = PeerGroupMode.ROUTE_META;
		for (AttachRateCell cell : attachRates.cells()) {
			if (!query.routes().isEmpty() && !query.routes().contains(cell.route())) {
				continue;
			}
			PeerGroup peers = peerGroupResolver.resolve(cell.route(), routes);
			if (peers.mode() == PeerGroupMode.ALL) {
				// One unclassified route is enough to stop calling the whole report like-for-like.
				reportMode = PeerGroupMode.ALL;
			}
			cells.add(leakageCell(cell, peers,
					slices.getOrDefault(new SliceKey(cell.dtdBand(), cell.productType()), List.of()),
					query.minBookings()));
		}

		List<LeakageCell> top = cells.stream()
				.filter(LeakageCell::isLeaking)
				// A thin cell can show a huge gap for no reason; it stays on the heat map, where it
				// is flagged, but it does not get to head a list people act on.
				.filter(cell -> !cell.lowSample())
				.sorted(Comparator.comparing(LeakageCell::leakedAmount).reversed())
				.limit(query.top())
				.toList();

		return new LeakageReport(attachRates.asOf(), query.from(), query.to(), reportMode,
				top, cells, totals(cells));
	}

	// --- One cell ---------------------------------------------------------------------------------

	private LeakageCell leakageCell(AttachRateCell cell, PeerGroup peers, List<AttachRateCell> slice,
			int minBookings) {

		List<AttachRateCell> peerCells = slice.stream()
				.filter(other -> peers.peers().contains(other.route()))
				// A peer too thin to trust its own rate is too thin to help set a baseline.
				.filter(other -> other.eligibleBookings() >= minBookings)
				.toList();

		boolean insufficientPeers = peerCells.size() < PeerGroup.MINIMUM_PEERS;
		Optional<BigDecimal> expected = insufficientPeers
				? Optional.empty()
				: median(peerCells.stream().map(AttachRateCell::attachRate)
						.filter(Optional::isPresent).map(Optional::get).toList());

		BigDecimal peerPrice = median(peerCells.stream().map(AttachRateCell::avgPrice)
				.filter(java.util.Objects::nonNull).toList()).orElse(null);

		BigDecimal actual = cell.attachRate().orElse(null);
		BigDecimal gap = (expected.isEmpty() || actual == null)
				? BigDecimal.ZERO
				: expected.get().subtract(actual).max(BigDecimal.ZERO);

		long leakedBookings = gap.multiply(BigDecimal.valueOf(cell.eligibleBookings()))
				.setScale(0, RoundingMode.HALF_UP).longValue();

		// A cell where nobody ever added the product has no price of its own - and that is exactly
		// the visibility-gap case worth the most attention, so fall back to what peers charge
		// rather than reporting no money at all. Which basis was used travels with the answer.
		BigDecimal price = cell.avgPrice() != null ? cell.avgPrice() : peerPrice;
		LeakageCell.PriceBasis basis = cell.avgPrice() != null ? LeakageCell.PriceBasis.CELL
				: (peerPrice != null ? LeakageCell.PriceBasis.PEER_MEDIAN : LeakageCell.PriceBasis.NONE);

		BigDecimal leakedAmount = price == null ? null
				: price.multiply(BigDecimal.valueOf(leakedBookings)).setScale(2, RoundingMode.HALF_UP);

		Map<AncillaryOutcome, BigDecimal> breakdown = breakdown(cell.outcomes());
		BigDecimal untrackedShare = share(cell.outcomes().untracked(), cell.bookings());

		return new LeakageCell(cell.route(), cell.dtdBand(), cell.productType(),
				cell.bookings(), cell.eligibleBookings(), cell.attachedBookings(),
				cell.attachRate(), expected, peerCells.size(), peers.mode(), insufficientPeers,
				leakedBookings, cell.avgPrice(), peerPrice, basis, leakedAmount, cell.currency(),
				breakdown, untrackedShare, dominant(breakdown, untrackedShare), cell.lowSample());
	}

	/**
	 * How the eligible non-buyers split. Deliberately over the eligible population only: a fare
	 * that included the bag and a booking from before tracking are not reasons someone declined,
	 * they are reasons the question does not apply.
	 */
	private Map<AncillaryOutcome, BigDecimal> breakdown(OutcomeCounts outcomes) {
		long nonBuyers = outcomes.eligibleNonBuyers();
		Map<AncillaryOutcome, BigDecimal> breakdown = new EnumMap<>(AncillaryOutcome.class);
		for (AncillaryOutcome outcome : List.of(AncillaryOutcome.REMOVED_AFTER_PAY_FAIL,
				AncillaryOutcome.ADDED_REMOVED, AncillaryOutcome.SHOWN_NOT_ADDED,
				AncillaryOutcome.NOT_SHOWN)) {
			breakdown.put(outcome, share(outcomes.get(outcome), nonBuyers));
		}
		return breakdown;
	}

	/**
	 * The reason to put on the cell, or MIXED when no single one explains most of it. UNTRACKED
	 * wins outright: if most of the cell predates measurement, every other share is computed from
	 * too little to argue with.
	 */
	private AncillaryOutcome dominant(Map<AncillaryOutcome, BigDecimal> breakdown, BigDecimal untrackedShare) {
		if (untrackedShare != null && untrackedShare.doubleValue() > LeakageCell.DOMINANCE_THRESHOLD) {
			return AncillaryOutcome.UNTRACKED;
		}
		return breakdown.entrySet().stream()
				.filter(entry -> entry.getValue() != null
						&& entry.getValue().doubleValue() > LeakageCell.DOMINANCE_THRESHOLD)
				.map(Map.Entry::getKey)
				.findFirst()
				.orElse(null);
	}

	private BigDecimal share(long part, long whole) {
		if (whole <= 0) {
			return BigDecimal.ZERO.setScale(4);
		}
		return BigDecimal.valueOf(part).divide(BigDecimal.valueOf(whole), 4, RoundingMode.HALF_UP);
	}

	/** Even counts average the two middle values, as a median should. */
	private Optional<BigDecimal> median(List<BigDecimal> values) {
		if (values.isEmpty()) {
			return Optional.empty();
		}
		List<BigDecimal> sorted = values.stream().sorted().toList();
		int size = sorted.size();
		if (size % 2 == 1) {
			return Optional.of(sorted.get(size / 2));
		}
		return Optional.of(sorted.get(size / 2 - 1).add(sorted.get(size / 2))
				.divide(BigDecimal.valueOf(2), AncillaryBucket.ATTACH_RATE_SCALE, RoundingMode.HALF_UP));
	}

	private Map<String, BigDecimal> totals(List<LeakageCell> cells) {
		Map<String, BigDecimal> totals = new LinkedHashMap<>();
		for (LeakageCell cell : cells) {
			if (!cell.isLeaking() || cell.currency() == null) {
				continue;
			}
			totals.merge(cell.currency(), cell.leakedAmount(), BigDecimal::add);
		}
		return totals;
	}

	private record SliceKey(DtdBand dtdBand, ProductType productType) {
	}
}
