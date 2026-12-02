package com.journey.ancillary.application;

import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AttachRateGrouping;
import com.journey.ancillary.domain.AttachRateQuery;

/**
 * What to report leakage for.
 *
 * <p>{@code routes} filters the <em>output</em> only. The baseline is always computed from every
 * route in the window, because narrowing the data to one route would leave it with no peers and
 * therefore no expectation to be measured against.
 */
public record LeakageQuery(
		List<String> routes,
		List<ProductType> productTypes,
		LocalDate from,
		LocalDate to,
		int top,
		int minBookings) {

	public static final int DEFAULT_TOP = 10;

	public LeakageQuery {
		routes = routes == null ? List.of() : List.copyOf(routes);
		productTypes = productTypes == null ? List.of() : List.copyOf(productTypes);
		if (from == null || to == null) {
			throw new IllegalArgumentException("from and to are required");
		}
		if (to.isBefore(from)) {
			throw new IllegalArgumentException("to cannot be before from");
		}
		if (top <= 0) {
			throw new IllegalArgumentException("top must be positive");
		}
		if (minBookings < 0) {
			throw new IllegalArgumentException("minBookings cannot be negative");
		}
	}

	/** The underlying attach-rate read: every route, banded, so peers are available. */
	AttachRateQuery toAttachRateQuery() {
		return new AttachRateQuery(List.of(), productTypes, List.of(), from, to,
				AttachRateGrouping.DTD_BAND, minBookings);
	}
}
