package com.journey.ancillary.api;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.ancillary.application.AttachRateReport;
import com.journey.ancillary.application.AttachRateService;
import com.journey.ancillary.domain.AncillaryBucketRefresher;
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
	private final AncillaryBucketRefresher refresher;
	private final Clock clock;

	public AncillaryController(AttachRateService attachRateService, AncillaryBucketRefresher refresher, Clock clock) {
		this.attachRateService = attachRateService;
		this.refresher = refresher;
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
		LocalDate resolvedFrom = from != null ? from
				: resolvedTo.minusDays(AttachRateQuery.DEFAULT_WINDOW_DAYS);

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
	 * Recomputes the bucket now.
	 *
	 * <p>Here for demos and for closing the loop in tests; in a deployment with real users this is
	 * an operator action and belongs behind an admin role. 202 rather than 200 because the answer
	 * describes work that has been done to a derived table, not a resource the caller now owns.
	 */
	@PostMapping("/refresh")
	public ResponseEntity<RefreshResponse> refresh() {
		RefreshResult result = refresher.refresh();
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
