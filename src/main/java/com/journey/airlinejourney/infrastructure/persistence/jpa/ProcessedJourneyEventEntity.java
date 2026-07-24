package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "processed_journey_event")
public class ProcessedJourneyEventEntity {

	@Id
	@Column(name = "event_id")
	private String eventId;

	@Column(name = "processed_at")
	private Instant processedAt;

	protected ProcessedJourneyEventEntity() {
	}

	public ProcessedJourneyEventEntity(String eventId, Instant processedAt) {
		this.eventId = eventId;
		this.processedAt = processedAt;
	}

	public String getEventId() {
		return eventId;
	}

	public Instant getProcessedAt() {
		return processedAt;
	}
}
