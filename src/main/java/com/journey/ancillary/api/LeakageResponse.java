package com.journey.ancillary.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Body of {@code GET /ancillary/leakage}.
 *
 * <p>{@code top} is the ranked list a person reads; {@code cells} is every cell, for the heat map.
 * Both are the same shape, so a client renders one component twice.
 *
 * @param peerGroupMode how the baselines were drawn. {@code ALL} means at least one route had no
 *                      classification and was compared against everything, which is worth knowing
 *                      before acting on the numbers.
 * @param totals        leaked amount per currency, never added across them
 */
public record LeakageResponse(
		Instant asOf,
		LocalDate from,
		LocalDate to,
		String peerGroupMode,
		List<LeakageCellResponse> top,
		List<LeakageCellResponse> cells,
		Map<String, BigDecimal> totals) {
}
