package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Instant;
import java.time.LocalDate;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "flight_retail_insight")
public class FlightRetailInsightEntity {

	@Id
	@Column(name = "insight_id")
	private String insightId;

	@Column(name = "flight_key")
	private String flightKey;

	@Column(name = "flight_number")
	private String flightNumber;

	private String origin;

	private String destination;

	@Column(name = "departure_date")
	private LocalDate departureDate;

	@Enumerated(EnumType.STRING)
	private FlightRetailInsightType type;

	@Column(name = "affected_journey_count")
	private int affectedJourneyCount;

	@Column(name = "detected_at")
	private Instant detectedAt;

	private String explanation;

	protected FlightRetailInsightEntity() {
	}

	public FlightRetailInsightEntity(String insightId, String flightKey, String flightNumber, String origin,
			String destination, LocalDate departureDate, FlightRetailInsightType type, int affectedJourneyCount,
			Instant detectedAt, String explanation) {
		this.insightId = insightId;
		this.flightKey = flightKey;
		this.flightNumber = flightNumber;
		this.origin = origin;
		this.destination = destination;
		this.departureDate = departureDate;
		this.type = type;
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
