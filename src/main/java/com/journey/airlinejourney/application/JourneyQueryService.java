package com.journey.airlinejourney.application;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.spi.JourneyAncillaryOutcomeView;

/**
 * Read-only query use cases for the Journeys screens. Both methods only read already-persisted
 * records through the repositories that own each piece of data; they perform no signal / insight /
 * suggested-action derivation, publish no events, trigger no flight aggregation and have no side
 * effects. In particular they never touch {@link PassengerJourneyStateRepository}, whose
 * {@code findOrCreate} writes.
 */
@Service
public class JourneyQueryService {

	/**
	 * Upper bound on the event history returned by {@link #findJourneyDetail}. The repository port
	 * requires an explicit limit; when a journey has more events than this, the most recent
	 * {@code MAX_EVENT_HISTORY} are returned (still oldest-first among themselves).
	 */
	static final int MAX_EVENT_HISTORY = 50;

	private final JourneyRepository journeyRepository;
	private final JourneyEventHistoryRepository eventHistoryRepository;
	private final JourneySignalRepository signalRepository;
	private final JourneyInsightRepository insightRepository;
	private final SuggestedActionRepository suggestedActionRepository;
	// Optional: no downstream read model registered simply means the field is absent.
	private final ObjectProvider<JourneyAncillaryOutcomeView> ancillaryOutcomeView;

	public JourneyQueryService(JourneyRepository journeyRepository,
			JourneyEventHistoryRepository eventHistoryRepository,
			JourneySignalRepository signalRepository,
			JourneyInsightRepository insightRepository,
			SuggestedActionRepository suggestedActionRepository,
			ObjectProvider<JourneyAncillaryOutcomeView> ancillaryOutcomeView) {
		this.journeyRepository = journeyRepository;
		this.eventHistoryRepository = eventHistoryRepository;
		this.signalRepository = signalRepository;
		this.insightRepository = insightRepository;
		this.suggestedActionRepository = suggestedActionRepository;
		this.ancillaryOutcomeView = ancillaryOutcomeView;
	}

	/**
	 * Lightweight summaries for the Journeys list, most recently updated first. Issues exactly one
	 * repository call: no event history, signals, insights or suggested actions are loaded here.
	 */
	@Transactional(readOnly = true)
	public List<JourneySummary> listJourneys() {
		return journeyRepository.findAllOrderedByUpdatedAtDesc().stream()
				.map(JourneySummary::from)
				.toList();
	}

	/**
	 * The persisted state and intelligence of a single journey, or {@link Optional#empty()} when no
	 * such journey exists — the delivery tier maps that to 404. Issues a fixed number of repository
	 * calls (one journey plus four child lookups) regardless of data size.
	 */
	@Transactional(readOnly = true)
	public Optional<JourneyDetail> findJourneyDetail(String journeyId) {
		if (journeyId == null || journeyId.isBlank()) {
			return Optional.empty();
		}

		return journeyRepository.findByJourneyId(journeyId).map(this::loadDetail);
	}

	private JourneyDetail loadDetail(Journey journey) {
		String journeyId = journey.getJourneyId();
		String passengerId = journey.getPassengerId();

		// Already ordered oldest-first by both repository adapters.
		List<JourneyEvent> events = eventHistoryRepository
				.findRecentByJourney(passengerId, journeyId, MAX_EVENT_HISTORY);

		// The signal port makes no ordering guarantee, so sort here rather than leave it undefined.
		List<JourneySignal> signals = signalRepository.findByJourneyId(journeyId).stream()
				.sorted(Comparator.comparing(JourneySignal::detectedAt))
				.toList();

		List<JourneyInsight> insights = insightRepository.findByJourneyId(journeyId);

		List<SuggestedAction> suggestedActions = suggestedActionRepository
				.findByPassengerIdAndJourneyId(passengerId, journeyId);

		JourneyAncillaryOutcomeView outcomeView = ancillaryOutcomeView.getIfAvailable();
		java.util.Map<String, String> ancillaryOutcomes = outcomeView == null
				? java.util.Map.of()
				: outcomeView.outcomesFor(journeyId);

		return new JourneyDetail(journey, events, signals, insights, suggestedActions, ancillaryOutcomes);
	}
}
