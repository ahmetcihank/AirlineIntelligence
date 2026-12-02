package com.journey.ancillary.domain;

import java.util.List;

/**
 * Stores the current route-level ancillary findings.
 *
 * <p>{@link #replaceAll} rather than upsert: the findings are a snapshot of the latest refresh,
 * and a cell that has stopped leaking must disappear rather than linger as a stale warning.
 */
public interface RouteAncillaryInsightRepository {

	void replaceAll(List<RouteAncillaryInsight> insights);

	/** Highest leaked amount first. */
	List<RouteAncillaryInsight> findTop(int limit);

	long count();
}
