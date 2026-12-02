package com.journey.ancillary.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.journey.ancillary.domain.LeakageCell;
import com.journey.ancillary.domain.PeerGroupMode;

/**
 * Where ancillary revenue is going missing.
 *
 * @param top    the worst cells by money, for the list a person reads first
 * @param cells  every cell, for the heat map; the same shape, unranked
 * @param totals leaked amount per currency. Currencies are never added together: the demo has one,
 *               a real airline has several, and a single mixed number would be worse than no
 *               number at all
 */
public record LeakageReport(
		Instant asOf,
		LocalDate from,
		LocalDate to,
		PeerGroupMode peerGroupMode,
		List<LeakageCell> top,
		List<LeakageCell> cells,
		Map<String, BigDecimal> totals) {

	public LeakageReport {
		top = top == null ? List.of() : List.copyOf(top);
		cells = cells == null ? List.of() : List.copyOf(cells);
		totals = totals == null ? Map.of() : Map.copyOf(totals);
	}
}
