package com.journey.airlinejourney.domain.action;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;

public class SuggestedActionDerivationService {

	private final SuggestedActionRepository actionRepository;

	public SuggestedActionDerivationService(SuggestedActionRepository actionRepository) {
		this.actionRepository = actionRepository;
	}

	public List<SuggestedAction> derive(List<JourneyInsight> insights) {
		if (insights == null) {
			throw new IllegalArgumentException("insights cannot be null");
		}

		return insights.stream()
				.map(this::deriveAction)
				.flatMap(Optional::stream)
				.map(actionRepository::save)
				.toList();
	}

	private Optional<SuggestedAction> deriveAction(JourneyInsight insight) {
		if (insight.type() == JourneyInsightType.PAYMENT_FRICTION) {
			return deriveAlternativePaymentAction(insight);
		}
		return Optional.empty();
	}

	private Optional<SuggestedAction> deriveAlternativePaymentAction(JourneyInsight insight) {
		return Optional.of(action(insight, SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD,
				"Payment friction insight indicates checkout conversion risk."));
	}

	private SuggestedAction action(JourneyInsight insight, SuggestedActionType actionType, String reason) {
		return new SuggestedAction(UUID.randomUUID().toString(), insight.passengerId(), insight.journeyId(),
				actionType, insight.insightId(), Instant.now(), reason);
	}
}
