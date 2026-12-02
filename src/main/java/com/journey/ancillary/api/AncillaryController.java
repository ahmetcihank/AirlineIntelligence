package com.journey.ancillary.api;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.ancillary.application.AncillaryRefreshService;
import com.journey.ancillary.application.AttachRateReport;
import com.journey.ancillary.application.AttachRateService;
import com.journey.ancillary.application.LeakageQuery;
import com.journey.ancillary.application.LeakageReport;
import com.journey.ancillary.application.LeakageService;
import com.journey.ancillary.domain.AttachRateGrouping;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.RefreshResult;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read API over the ancillary bucket.
 *
 * <p>Parameter validation raises {@link IllegalArgumentException}, which the application's existing
 * advice maps to 400; the delivery tier does no business logic beyond turning request parameters
 * into a query and the report into DTOs.
 */
@RestController
@RequestMapping("/ancillary")
public class AncillaryController {

	private final AttachRateService attachRateService;
	private final LeakageService leakageService;
	private final AncillaryRefreshService refreshService;
	private final com.journey.ancillary.domain.AncillaryActionPolicy actionPolicy;
	private final com.journey.ancillary.application.AncillaryProperties properties;
	private final Clock clock;

	public AncillaryController(AttachRateService attachRateService, LeakageService leakageService,
			AncillaryRefreshService refreshService,
			com.journey.ancillary.domain.AncillaryActionPolicy actionPolicy,
			com.journey.ancillary.application.AncillaryProperties properties, Clock clock) {
		this.attachRateService = attachRateService;
		this.leakageService = leakageService;
		this.refreshService = refreshService;
		this.actionPolicy = actionPolicy;
		this.properties = properties;
		this.clock = clock;
	}

	/**
	 * Attach rate by route, days-to-departure and product type.
	 *
	 * <p>Every filter is optional and omitting one aggregates that dimension away rather than
	 * excluding it, so the bare endpoint answers "the last thirty days, everywhere".
	 */
	@GetMapping("/attach-rate")
	public ResponseEntity<AttachRateResponse> attachRate(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String route,
			@RequestParam(required = false) String productType,
			@RequestParam(required = false) String salesChannel,
			@RequestParam(required = false) AttachRateGrouping groupBy,
			@RequestParam(required = false) Integer minBookings) {

		LocalDate resolvedTo = to != null ? to : LocalDate.now(clock.withZone(ZoneOffset.UTC));
		LocalDate resolvedFrom = from != null ? from : resolvedTo.minusDays(properties.getWindowDays());

		AttachRateQuery query = new AttachRateQuery(
				csv(route, Function.identity()),
				csv(productType, value -> parse(ProductType.class, value, "productType")),
				csv(salesChannel, value -> parse(SalesChannel.class, value, "salesChannel")),
				resolvedFrom,
				resolvedTo,
				groupBy == null ? AttachRateGrouping.DTD_BAND : groupBy,
				minBookings == null ? AttachRateQuery.DEFAULT_MIN_BOOKINGS : minBookings);

		AttachRateReport report = attachRateService.attachRate(query);
		return ResponseEntity.ok(AttachRateResponse.from(report));
	}

	/**
	 * Where ancillary revenue is going missing, and why.
	 *
	 * <p>{@code route} narrows what comes back, never what the baseline is drawn from: a report
	 * filtered to one route would leave that route with no peers and therefore nothing to be
	 * measured against.
	 */
	@GetMapping("/leakage")
	public ResponseEntity<LeakageResponse> leakage(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String route,
			@RequestParam(required = false) String productType,
			@RequestParam(required = false) Integer top,
			@RequestParam(required = false) Integer minBookings) {

		LocalDate resolvedTo = to != null ? to : LocalDate.now(clock.withZone(ZoneOffset.UTC));
		LocalDate resolvedFrom = from != null ? from : resolvedTo.minusDays(properties.getWindowDays());

		LeakageQuery query = new LeakageQuery(
				csv(route, Function.identity()),
				csv(productType, value -> parse(ProductType.class, value, "productType")),
				resolvedFrom,
				resolvedTo,
				top == null ? LeakageQuery.DEFAULT_TOP : top,
				minBookings == null ? AttachRateQuery.DEFAULT_MIN_BOOKINGS : minBookings);

		LeakageReport report = leakageService.leakage(query);

		return ResponseEntity.ok(new LeakageResponse(
				report.asOf(), report.from(), report.to(), report.peerGroupMode().name(),
				report.top().stream().map(this::toResponse).toList(),
				report.cells().stream().map(this::toResponse).toList(),
				report.totals()));
	}

	/** Attaches the diagnosis and the suggestion, where the cell earns one. */
	private LeakageCellResponse toResponse(com.journey.ancillary.domain.LeakageCell cell) {
		return actionPolicy.recommend(cell)
				.map(recommendation -> LeakageCellResponse.from(cell,
						InsightResponse.from(recommendation,
								com.journey.ancillary.domain.InsightConfidence.of(
										cell.eligibleBookings(), cell.peerCount())),
						SuggestedActionResponse.from(recommendation)))
				.orElseGet(() -> LeakageCellResponse.from(cell, null, null));
	}

	/**
	 * Recomputes the bucket now.
	 *
	 * <p>Here for demos and for closing the loop in tests; in a deployment with real users this is
	 * an operator action and belongs behind an admin role. 202 rather than 200 because the answer
	 * describes work that has been done to a derived table, not a resource the caller now owns.
	 */
	@PostMapping("/refresh")
	public ResponseEntity<RefreshResponse> refresh() {
		RefreshResult result = refreshService.refresh();
		return ResponseEntity.status(HttpStatus.ACCEPTED).body(RefreshResponse.from(result));
	}

	/**
	 * Comma-separated multi-values ({@code route=IST-LHR,IST-AMS}). Blank entries are dropped so a
	 * trailing comma is not read as an empty filter value that matches nothing.
	 */
	private <T> List<T> csv(String raw, Function<String, T> mapper) {
		if (raw == null || raw.isBlank()) {
			return List.of();
		}
		List<T> values = new ArrayList<>();
		for (String part : raw.split(",")) {
			String trimmed = part.trim();
			if (!trimmed.isEmpty()) {
				values.add(mapper.apply(trimmed));
			}
		}
		return List.copyOf(values);
	}

	private <E extends Enum<E>> E parse(Class<E> type, String value, String parameterName) {
		try {
			return Enum.valueOf(type, value.toUpperCase(java.util.Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("Unsupported " + parameterName + ": " + value, ex);
		}
	}
}
