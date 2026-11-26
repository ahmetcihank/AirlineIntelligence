package com.journey.ancillary.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.ancillary.application.AttachRateReport;
import com.journey.ancillary.domain.AttachRateGrouping;

/**
 * The attach-rate payload. A heat map and a ranked list are both views of this one response; the
 * endpoint does not branch on which the caller intends to draw.
 */
public record AttachRateResponse(
		Instant asOf,
		LocalDate from,
		LocalDate to,
		AttachRateGrouping groupBy,
		List<AttachRateCellResponse> cells,
		AttachRateTotalsResponse totals) {

	public static AttachRateResponse from(AttachRateReport report) {
		return new AttachRateResponse(
				report.asOf(),
				report.from(),
				report.to(),
				report.groupBy(),
				report.cells().stream().map(AttachRateCellResponse::from).toList(),
				AttachRateTotalsResponse.from(report.totals()));
	}
}
