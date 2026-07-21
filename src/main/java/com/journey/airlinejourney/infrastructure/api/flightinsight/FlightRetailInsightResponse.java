package com.journey.airlinejourney.infrastructure.api.flightinsight;

import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;

public record FlightRetailInsightResponse(
		String flightKey,
		String flightNumber,
		String origin,
		String destination,
		LocalDate departureDate,
		List<FlightRetailInsightItemResponse> insights
) {

	public static FlightRetailInsightResponse from(
			String flightKey,
			List<FlightRetailInsight> domainInsights) {

		if (domainInsights == null || domainInsights.isEmpty()) {
			return new FlightRetailInsightResponse(
					flightKey,
					null,
					null,
					null,
					null,
					List.of()
			);
		}

		FlightRetailInsight first = domainInsights.getFirst();

		List<FlightRetailInsightItemResponse> items = domainInsights.stream()
				.map(FlightRetailInsightItemResponse::from)
				.toList();

		return new FlightRetailInsightResponse(
				first.getFlightKey(),
				first.getFlightNumber(),
				first.getOrigin(),
				first.getDestination(),
				first.getDepartureDate(),
				items
		);
	}
}
