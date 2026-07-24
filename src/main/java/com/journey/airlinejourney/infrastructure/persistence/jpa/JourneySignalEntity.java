package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "journey_signal")
public class JourneySignalEntity {

	@Id
	@Column(name = "signal_id")
	private String signalId;

	@Column(name = "passenger_id")
	private String passengerId;

	@Column(name = "journey_id")
	private String journeyId;

	@Enumerated(EnumType.STRING)
	@Column(name = "signal_type")
	private JourneySignalType signalType;

	@Enumerated(EnumType.STRING)
	@Column(name = "source_event_type")
	private JourneyEventType sourceEventType;

	@Column(name = "detected_at")
	private Instant detectedAt;

	private double confidence;

	private String reason;

	protected JourneySignalEntity() {
	}

	public JourneySignalEntity(String signalId, String passengerId, String journeyId, JourneySignalType signalType,
			JourneyEventType sourceEventType, Instant detectedAt, double confidence, String reason) {
		this.signalId = signalId;
		this.passengerId = passengerId;
		this.journeyId = journeyId;
		this.signalType = signalType;
		this.sourceEventType = sourceEventType;
		this.detectedAt = detectedAt;
		this.confidence = confidence;
		this.reason = reason;
	}

	public String getSignalId() {
		return signalId;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public String getJourneyId() {
		return journeyId;
	}

	public JourneySignalType getSignalType() {
		return signalType;
	}

	public JourneyEventType getSourceEventType() {
		return sourceEventType;
	}

	public Instant getDetectedAt() {
		return detectedAt;
	}

	public double getConfidence() {
		return confidence;
	}

	public String getReason() {
		return reason;
	}
}
