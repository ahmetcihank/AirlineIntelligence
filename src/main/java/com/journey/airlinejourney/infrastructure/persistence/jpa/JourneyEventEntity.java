package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "journey_event_history")
public class JourneyEventEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long seq;

	@Column(name = "event_id")
	private String eventId;

	@Column(name = "event_version")
	private int eventVersion;

	@Enumerated(EnumType.STRING)
	@Column(name = "event_type")
	private JourneyEventType eventType;

	@Column(name = "journey_id")
	private String journeyId;

	@Column(name = "passenger_id")
	private String passengerId;

	@Column(name = "occurred_at")
	private Instant occurredAt;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "payload")
	private String payload;

	protected JourneyEventEntity() {
	}

	public JourneyEventEntity(String eventId, int eventVersion, JourneyEventType eventType, String journeyId,
			String passengerId, Instant occurredAt, String payload) {
		this.eventId = eventId;
		this.eventVersion = eventVersion;
		this.eventType = eventType;
		this.journeyId = journeyId;
		this.passengerId = passengerId;
		this.occurredAt = occurredAt;
		this.payload = payload;
	}

	public Long getSeq() {
		return seq;
	}

	public String getEventId() {
		return eventId;
	}

	public int getEventVersion() {
		return eventVersion;
	}

	public JourneyEventType getEventType() {
		return eventType;
	}

	public String getJourneyId() {
		return journeyId;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

	public String getPayload() {
		return payload;
	}
}
