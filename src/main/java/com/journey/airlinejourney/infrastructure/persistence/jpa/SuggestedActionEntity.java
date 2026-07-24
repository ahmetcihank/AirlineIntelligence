package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Instant;

import com.journey.airlinejourney.domain.action.SuggestedActionType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "suggested_action")
public class SuggestedActionEntity {

	@Id
	@Column(name = "action_id")
	private String actionId;

	@Column(name = "passenger_id")
	private String passengerId;

	@Column(name = "journey_id")
	private String journeyId;

	@Enumerated(EnumType.STRING)
	@Column(name = "action_type")
	private SuggestedActionType actionType;

	@Column(name = "source_insight_id")
	private String sourceInsightId;

	@Column(name = "suggested_at")
	private Instant suggestedAt;

	private String reason;

	protected SuggestedActionEntity() {
	}

	public SuggestedActionEntity(String actionId, String passengerId, String journeyId, SuggestedActionType actionType,
			String sourceInsightId, Instant suggestedAt, String reason) {
		this.actionId = actionId;
		this.passengerId = passengerId;
		this.journeyId = journeyId;
		this.actionType = actionType;
		this.sourceInsightId = sourceInsightId;
		this.suggestedAt = suggestedAt;
		this.reason = reason;
	}

	public String getActionId() {
		return actionId;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public String getJourneyId() {
		return journeyId;
	}

	public SuggestedActionType getActionType() {
		return actionType;
	}

	public String getSourceInsightId() {
		return sourceInsightId;
	}

	public Instant getSuggestedAt() {
		return suggestedAt;
	}

	public String getReason() {
		return reason;
	}
}
