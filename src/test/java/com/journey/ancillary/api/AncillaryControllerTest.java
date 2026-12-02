package com.journey.ancillary.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.ancillary.application.AttachRateReport;
import com.journey.ancillary.application.AttachRateService;
import com.journey.ancillary.application.AttachRateTotals;
import com.journey.ancillary.application.AncillaryRefreshService;
import com.journey.ancillary.application.LeakageQuery;
import com.journey.ancillary.application.LeakageReport;
import com.journey.ancillary.application.LeakageService;
import com.journey.ancillary.domain.AncillaryActionPolicy;
import com.journey.ancillary.domain.AttachRateGrouping;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.RefreshResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Parameter handling in the delivery tier: defaults, multi-values and rejected input. */
class AncillaryControllerTest {

	private static final Instant NOW = Instant.parse("2026-11-19T14:07:00Z");
	private static final LocalDate TODAY = LocalDate.of(2026, 11, 19);

	private AttachRateService service;
	private LeakageService leakageService;
	private AncillaryRefreshService refreshService;
	private AncillaryController controller;

	@BeforeEach
	void setUp() {
		service = mock(AttachRateService.class);
		leakageService = mock(LeakageService.class);
		refreshService = mock(AncillaryRefreshService.class);
		controller = new AncillaryController(service, leakageService, refreshService,
				new AncillaryActionPolicy(), new com.journey.ancillary.application.AncillaryProperties(),
				Clock.fixed(NOW, ZoneOffset.UTC));
		when(service.attachRate(any())).thenReturn(emptyReport());
	}

	@Test
	void defaultsToTheLastThirtyDaysBandedAcrossEveryFilter() {
		controller.attachRate(null, null, null, null, null, null, null);

		AttachRateQuery query = capturedQuery();
		assertEquals(TODAY, query.to());
		assertEquals(TODAY.minusDays(30), query.from());
		assertEquals(AttachRateGrouping.DTD_BAND, query.groupBy());
		assertEquals(20, query.minBookings());
		assertTrue(query.routes().isEmpty(), "an omitted filter widens the query");
		assertTrue(query.productTypes().isEmpty());
		assertTrue(query.salesChannels().isEmpty());
	}

	@Test
	void splitsCommaSeparatedFilters() {
		controller.attachRate(null, null, "IST-LHR, IST-AMS", "BAG,SEAT", "WEB", null, null);

		AttachRateQuery query = capturedQuery();
		assertEquals(List.of("IST-LHR", "IST-AMS"), query.routes());
		assertEquals(List.of(ProductType.BAG, ProductType.SEAT), query.productTypes());
		assertEquals(List.of(SalesChannel.WEB), query.salesChannels());
	}

	@Test
	void acceptsFilterValuesInAnyCase() {
		controller.attachRate(null, null, null, "bag", "mobile", null, null);

		AttachRateQuery query = capturedQuery();
		assertEquals(List.of(ProductType.BAG), query.productTypes());
		assertEquals(List.of(SalesChannel.MOBILE), query.salesChannels());
	}

	@Test
	void ignoresAnEmptyFilterEntryRatherThanMatchingNothing() {
		controller.attachRate(null, null, "IST-LHR,", null, null, null, null);

		assertEquals(List.of("IST-LHR"), capturedQuery().routes());
	}

	@Test
	void passesAnExplicitWindowThrough() {
		controller.attachRate(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31),
				null, null, null, AttachRateGrouping.DTD, 5);

		AttachRateQuery query = capturedQuery();
		assertEquals(LocalDate.of(2026, 10, 1), query.from());
		assertEquals(LocalDate.of(2026, 10, 31), query.to());
		assertEquals(AttachRateGrouping.DTD, query.groupBy());
		assertEquals(5, query.minBookings());
	}

	@Test
	void rejectsAnUnknownProductType() {
		IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
				() -> controller.attachRate(null, null, null, "LOUNGE", null, null, null));

		assertTrue(thrown.getMessage().contains("productType"));
	}

	@Test
	void rejectsAWindowThatEndsBeforeItStarts() {
		assertThrows(IllegalArgumentException.class, () -> controller.attachRate(
				LocalDate.of(2026, 10, 31), LocalDate.of(2026, 10, 1), null, null, null, null, null));
	}

	@Test
	void leakageDefaultsToTheLastThirtyDaysAndTheTopTen() {
		when(leakageService.leakage(any())).thenReturn(emptyLeakageReport());

		controller.leakage(null, null, null, null, null, null);

		LeakageQuery query = capturedLeakageQuery();
		assertEquals(TODAY, query.to());
		assertEquals(TODAY.minusDays(30), query.from());
		assertEquals(10, query.top());
		assertEquals(20, query.minBookings());
	}

	@Test
	void leakageNarrowsItsOutputButNotItsBaseline() {
		when(leakageService.leakage(any())).thenReturn(emptyLeakageReport());

		controller.leakage(null, null, "IST-CDG,IST-LHR", "BAG", 3, 50);

		LeakageQuery query = capturedLeakageQuery();
		assertEquals(List.of("IST-CDG", "IST-LHR"), query.routes());
		assertEquals(List.of(ProductType.BAG), query.productTypes());
		assertEquals(3, query.top());
	}

	@Test
	void rejectsAnUnknownProductTypeOnLeakage() {
		assertThrows(IllegalArgumentException.class,
				() -> controller.leakage(null, null, null, "SUITCASE", null, null));
	}

	private LeakageQuery capturedLeakageQuery() {
		ArgumentCaptor<LeakageQuery> captor = ArgumentCaptor.forClass(LeakageQuery.class);
		verify(leakageService).leakage(captor.capture());
		return captor.getValue();
	}

	private LeakageReport emptyLeakageReport() {
		return new LeakageReport(NOW, TODAY.minusDays(30), TODAY,
				com.journey.ancillary.domain.PeerGroupMode.ROUTE_META, List.of(), List.of(),
				java.util.Map.of());
	}

	@Test
	void reportsARefreshAsAccepted() {
		when(refreshService.refresh()).thenReturn(new RefreshResult(NOW, 1234, 56));

		ResponseEntity<RefreshResponse> response = controller.refresh();

		assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
		assertEquals(new RefreshResponse(NOW, 1234, 56), response.getBody());
	}

	private AttachRateQuery capturedQuery() {
		ArgumentCaptor<AttachRateQuery> captor = ArgumentCaptor.forClass(AttachRateQuery.class);
		org.mockito.Mockito.verify(service).attachRate(captor.capture());
		return captor.getValue();
	}

	private AttachRateReport emptyReport() {
		return new AttachRateReport(NOW, TODAY.minusDays(30), TODAY, AttachRateGrouping.DTD_BAND,
				List.of(), new AttachRateTotals(0, Map.of()));
	}
}
