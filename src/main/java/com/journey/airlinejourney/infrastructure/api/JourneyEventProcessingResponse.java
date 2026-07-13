package com.journey.airlinejourney.infrastructure.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailImpactType;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightSeverity;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.application.JourneyEventProcessingResult;
import com.journey.airlinejourney.application.JourneyEventProcessingStatus;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.signal.JourneySignal;

public record JourneyEventProcessingResponse(
		String status,
		StateResponse state,
		List<SignalResponse> signals,
		List<InsightResponse> insights,
		List<FlightRetailInsightResponse> flightRetailInsights,
		List<SuggestedActionResponse> suggestedActions
) {

	public static JourneyEventProcessingResponse from(JourneyEventProcessingResult result) {
		return new JourneyEventProcessingResponse(result.status().name(), StateResponse.from(result.state()),
				result.signals().stream().map(SignalResponse::from).toList(),
				result.insights().stream().map(InsightResponse::from).toList(),
				result.flightRetailInsights().stream().map(FlightRetailInsightResponse::from).toList(),
				result.suggestedActions().stream().map(SuggestedActionResponse::from).toList());
	}

	public static JourneyEventProcessingResponse failedValidation() {
		return new JourneyEventProcessingResponse(JourneyEventProcessingStatus.FAILED_VALIDATION.name(), null,
				List.of(), List.of(), List.of(), List.of());
	}

	public record StateResponse(
			String passengerId,
			String journeyId,
			String journeyStage,
			JourneyEventType lastEventType,
			FlightContextResponse flightContext,
			ChannelContextResponse channelContext
	) {
		static StateResponse from(PassengerJourneyState state) {
			if (state == null) {
				return null;
			}
			return new StateResponse(state.getPassengerId(), state.getJourneyId(), state.getCurrentStage().name(),
					state.getLastEventType(),
					state.getFlightContext().map(FlightContextResponse::from).orElse(null),
					state.getChannelContext().map(ChannelContextResponse::from).orElse(null));
		}
	}

	public record FlightContextResponse(
			String flightNumber,
			String origin,
			String destination,
			LocalDate departureDate
	) {
		static FlightContextResponse from(FlightContext fc) {
			return new FlightContextResponse(fc.flightNumber(), fc.origin(), fc.destination(), fc.departureDate());
		}
	}

	public record ChannelContextResponse(
			String salesChannel
	) {
		static ChannelContextResponse from(ChannelContext cc) {
			return new ChannelContextResponse(cc.salesChannel().name());
		}
	}

	public record SignalResponse(
			String signalId,
			String type,
			JourneyEventType sourceEventType,
			Instant detectedAt,
			double confidence,
			String reason
	) {
		static SignalResponse from(JourneySignal signal) {
			return new SignalResponse(signal.signalId(), signal.signalType().name(), signal.sourceEventType(),
					signal.detectedAt(), signal.confidence(), signal.reason());
		}
	}

	public record InsightResponse(
			String insightId,
			String passengerId,
			String journeyId,
			JourneyInsightType type,
			BusinessImpactType businessImpact,
			InsightSeverity severity,
			String sourceSignalId,
			Instant detectedAt,
			String explanation
	) {
		static InsightResponse from(JourneyInsight insight) {
			return new InsightResponse(insight.insightId(), insight.passengerId(), insight.journeyId(),
					insight.type(), insight.businessImpact(), insight.severity(), insight.sourceSignalId(),
					insight.detectedAt(), insight.explanation());
		}
	}

	public record FlightRetailInsightResponse(
			String insightId,
			String flightKey,
			String flightNumber,
			String origin,
			String destination,
			LocalDate departureDate,
			FlightRetailInsightType type,
			FlightRetailImpactType impact,
			FlightRetailInsightSeverity severity,
			int affectedJourneyCount,
			Instant detectedAt,
			String explanation
	) {
		static FlightRetailInsightResponse from(FlightRetailInsight insight) {
			return new FlightRetailInsightResponse(insight.getInsightId(), insight.getFlightKey(),
					insight.getFlightNumber(), insight.getOrigin(), insight.getDestination(),
					insight.getDepartureDate(), insight.getType(), insight.getImpact(), insight.getSeverity(),
					insight.getAffectedJourneyCount(), insight.getDetectedAt(), insight.getExplanation());
		}
	}

	public record SuggestedActionResponse(
			String actionId,
			String type,
			String sourceInsightId,
			Instant suggestedAt,
			String reason
	) {
		static SuggestedActionResponse from(SuggestedAction action) {
			return new SuggestedActionResponse(action.actionId(), action.actionType().name(),
					action.sourceInsightId(), action.suggestedAt(), action.reason());
		}
	}
}
