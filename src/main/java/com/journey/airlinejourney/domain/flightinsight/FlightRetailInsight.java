package com.journey.airlinejourney.domain.flightinsight;

import java.time.Instant;
import java.time.LocalDate;

public class FlightRetailInsight {

	private final String insightId;
	private final String flightKey;
	private final String flightNumber;
	private final String origin;
	private final String destination;
	private final LocalDate departureDate;
	private final FlightRetailInsightType type;
	private final FlightRetailImpactType impact;
	private final FlightRetailInsightSeverity severity;
	private final int affectedJourneyCount;
	private final Instant detectedAt;
	private final String explanation;

	public FlightRetailInsight(String insightId, String flightKey, String flightNumber, String origin,
			String destination, LocalDate departureDate, FlightRetailInsightType type,
			FlightRetailImpactType impact, FlightRetailInsightSeverity severity, int affectedJourneyCount,
			Instant detectedAt, String explanation) {
		if (insightId == null || insightId.isBlank()) {
			throw new IllegalArgumentException("insightId cannot be null or blank");
		}
		if (flightKey == null || flightKey.isBlank()) {
			throw new IllegalArgumentException("flightKey cannot be null or blank");
		}
		if (flightNumber == null || flightNumber.isBlank()) {
			throw new IllegalArgumentException("flightNumber cannot be null or blank");
		}
		if (departureDate == null) {
			throw new IllegalArgumentException("departureDate cannot be null");
		}
		if (type == null) {
			throw new IllegalArgumentException("type cannot be null");
		}
		if (impact == null) {
			throw new IllegalArgumentException("impact cannot be null");
		}
		if (severity == null) {
			throw new IllegalArgumentException("severity cannot be null");
		}
		if (affectedJourneyCount < 1) {
			throw new IllegalArgumentException("affectedJourneyCount must be positive");
		}
		if (detectedAt == null) {
			throw new IllegalArgumentException("detectedAt cannot be null");
		}
		if (explanation == null || explanation.isBlank()) {
			throw new IllegalArgumentException("explanation cannot be null or blank");
		}
		this.insightId = insightId;
		this.flightKey = flightKey;
		this.flightNumber = flightNumber;
		this.origin = origin;
		this.destination = destination;
		this.departureDate = departureDate;
		this.type = type;
		this.impact = impact;
		this.severity = severity;
		this.affectedJourneyCount = affectedJourneyCount;
		this.detectedAt = detectedAt;
		this.explanation = explanation;
	}

	public String getInsightId() {
		return insightId;
	}

	public String getFlightKey() {
		return flightKey;
	}

	public String getFlightNumber() {
		return flightNumber;
	}

	public String getOrigin() {
		return origin;
	}

	public String getDestination() {
		return destination;
	}

	public LocalDate getDepartureDate() {
		return departureDate;
	}

	public FlightRetailInsightType getType() {
		return type;
	}

	public FlightRetailImpactType getImpact() {
		return impact;
	}

	public FlightRetailInsightSeverity getSeverity() {
		return severity;
	}

	public int getAffectedJourneyCount() {
		return affectedJourneyCount;
	}

	public Instant getDetectedAt() {
		return detectedAt;
	}

	public String getExplanation() {
		return explanation;
	}
}
