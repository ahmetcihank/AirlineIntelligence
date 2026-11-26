package com.journey.ancillary.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.ancillary.domain.AttachRateCell;
import com.journey.ancillary.domain.AttachRateGrouping;

/**
 * The answer to one attach-rate question: the cells, their totals, and how old the underlying
 * numbers are.
 *
 * @param asOf when the bucket table was last recomputed. Carried on every response so a caller can
 *             tell a quiet hour from a stale one.
 */
public record AttachRateReport(
		Instant asOf,
		LocalDate from,
		LocalDate to,
		AttachRateGrouping groupBy,
		List<AttachRateCell> cells,
		AttachRateTotals totals) {

	public AttachRateReport {
		cells = cells == null ? List.of() : List.copyOf(cells);
	}
}
