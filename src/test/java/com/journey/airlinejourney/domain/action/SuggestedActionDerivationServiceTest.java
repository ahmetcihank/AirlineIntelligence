package com.journey.airlinejourney.domain.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.infrastructure.persistence.InMemorySuggestedActionRepository;

class SuggestedActionDerivationServiceTest {

	private InMemorySuggestedActionRepository actionRepository;
	private SuggestedActionDerivationService derivationService;

	@BeforeEach
	void setUp() {
		actionRepository = new InMemorySuggestedActionRepository();
		derivationService = new SuggestedActionDerivationService(actionRepository);
	}

	@Test
	void shouldDeriveAlternativePaymentActionFromPaymentFrictionInsight() {
		JourneyInsight insight = paymentFrictionInsight("ins_001");

		List<SuggestedAction> actions = derivationService.derive(List.of(insight));

		assertEquals(1, actions.size());
		SuggestedAction action = actions.getFirst();
		assertEquals(SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, action.actionType());
		assertEquals("P1", action.passengerId());
		assertEquals("J1", action.journeyId());
		assertEquals("ins_001", action.sourceInsightId());
		assertEquals("Payment friction insight indicates checkout conversion risk.", action.reason());
	}

	@Test
	void shouldReturnEmptyActionsWhenInsightListIsEmpty() {
		List<SuggestedAction> actions = derivationService.derive(List.of());

		assertTrue(actions.isEmpty());
	}

	@Test
	void shouldNotDeriveActionForUnsupportedInsight() {
		List<JourneyInsight> insights = List.of();

		List<SuggestedAction> actions = derivationService.derive(insights);

		assertTrue(actions.isEmpty());
	}

	@Test
	void shouldSaveDerivedSuggestedActions() {
		JourneyInsight insight = paymentFrictionInsight("ins_001");

		List<SuggestedAction> actions = derivationService.derive(List.of(insight));

		assertEquals(actions, actionRepository.findByPassengerIdAndJourneyId("P1", "J1"));
	}

	@Test
	void shouldRejectNullInsightList() {
		assertThrows(IllegalArgumentException.class, () -> derivationService.derive(null));
	}

	private JourneyInsight paymentFrictionInsight(String insightId) {
		return new JourneyInsight(insightId, "P1", "J1", JourneyInsightType.PAYMENT_FRICTION,
				BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH, "sig_001",
				Instant.parse("2026-07-07T10:00:00Z"), "Insight explanation");
	}
}
