package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Instant;
import java.time.LocalDate;

import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "journey_insight")
public class JourneyInsightEntity {

	@Id
	@Column(name = "insight_id")
	private String insightId;

	@Column(name = "passenger_id")
	private String passengerId;

	@Column(name = "journey_id")
	private String journeyId;

	@Enumerated(EnumType.STRING)
	private JourneyInsightType type;

	@Enumerated(EnumType.STRING)
	@Column(name = "business_impact")
	private BusinessImpactType businessImpact;

	@Enumerated(EnumType.STRING)
	private InsightSeverity severity;

	@Column(name = "source_signal_id")
	private String sourceSignalId;

	@Column(name = "detected_at")
	private Instant detectedAt;

	private String explanation;

	@Column(name = "flight_key")
	private String flightKey;

	@Column(name = "flight_number")
	private String flightNumber;

	private String origin;

	private String destination;

	@Column(name = "departure_date")
	private LocalDate departureDate;

	protected JourneyInsightEntity() {
	}

	public JourneyInsightEntity(String insightId, String passengerId, String journeyId, JourneyInsightType type,
			BusinessImpactType businessImpact, InsightSeverity severity, String sourceSignalId, Instant detectedAt,
			String explanation, String flightKey, String flightNumber, String origin, String destination,
			LocalDate departureDate) {
		this.insightId = insightId;
		this.passengerId = passengerId;
		this.journeyId = journeyId;
		this.type = type;
		this.businessImpact = businessImpact;
		this.severity = severity;
		this.sourceSignalId = sourceSignalId;
		this.detectedAt = detectedAt;
		this.explanation = explanation;
		this.flightKey = flightKey;
		this.flightNumber = flightNumber;
		this.origin = origin;
		this.destination = destination;
		this.departureDate = departureDate;
	}

	public String getInsightId() {
		return insightId;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public String getJourneyId() {
		return journeyId;
	}

	public JourneyInsightType getType() {
		return type;
	}

	public BusinessImpactType getBusinessImpact() {
		return businessImpact;
	}

	public InsightSeverity getSeverity() {
		return severity;
	}

	public String getSourceSignalId() {
		return sourceSignalId;
	}

	public Instant getDetectedAt() {
		return detectedAt;
	}

	public String getExplanation() {
		return explanation;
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
}
