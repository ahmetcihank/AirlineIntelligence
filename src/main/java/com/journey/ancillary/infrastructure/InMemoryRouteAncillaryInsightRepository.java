package com.journey.ancillary.infrastructure;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.journey.ancillary.domain.RouteAncillaryInsight;
import com.journey.ancillary.domain.RouteAncillaryInsightRepository;

/**
 * Holds the latest findings in a single reference, swapped atomically. A reader either sees the
 * previous snapshot or the new one, never a half-written mix — the same guarantee the PostgreSQL
 * adapter gets from its transaction.
 */
public class InMemoryRouteAncillaryInsightRepository implements RouteAncillaryInsightRepository {

	private final AtomicReference<List<RouteAncillaryInsight>> insights =
			new AtomicReference<>(List.of());

	@Override
	public void replaceAll(List<RouteAncillaryInsight> replacement) {
		insights.set(replacement == null ? List.of() : List.copyOf(replacement));
	}

	@Override
	public List<RouteAncillaryInsight> findTop(int limit) {
		if (limit <= 0) {
			return List.of();
		}
		return insights.get().stream()
				.sorted(Comparator.comparing(RouteAncillaryInsight::leakedAmount).reversed())
				.limit(limit)
				.toList();
	}

	@Override
	public long count() {
		return insights.get().size();
	}
}
