package com.journey.ancillary.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Who a route is compared against.
 *
 * <p>The failure mode worth guarding is a confident baseline drawn from routes that have nothing
 * in common with the one being measured — the number looks the same either way, so only the mode
 * reported alongside it tells a reader whether to believe it.
 */
class PeerGroupTest {

	private static final List<String> EVERY_ROUTE =
			List.of("IST-LHR", "IST-AMS", "IST-CDG", "IST-FRA", "IST-MAD", "SAW-FRA");

	@Test
	void comparesLikeWithLikeWhenEveryRouteIsClassified() {
		PeerGroup peers = resolver(shortHaul()).resolve("IST-CDG", EVERY_ROUTE);

		assertEquals(PeerGroupMode.ROUTE_META, peers.mode());
		assertEquals(Set.of("IST-LHR", "IST-AMS", "IST-FRA", "IST-MAD"), Set.copyOf(peers.peers()));
		assertTrue(peers.isSufficient());
	}

	@Test
	void neverComparesARouteAgainstItself() {
		PeerGroup peers = resolver(shortHaul()).resolve("IST-CDG", EVERY_ROUTE);

		assertFalse(peers.peers().contains("IST-CDG"),
				"a leaking route in its own peer group pulls the baseline towards itself "
						+ "and partly hides the gap being measured");
	}

	@Test
	void fallsBackToEveryRouteWhenTheClassificationIsEmpty() {
		PeerGroup peers = resolver(Map.of()).resolve("IST-CDG", EVERY_ROUTE);

		assertEquals(PeerGroupMode.ALL, peers.mode());
		assertEquals(5, peers.size());
	}

	@Test
	void fallsBackToEveryRouteWhenThisRouteIsUnclassified() {
		PeerGroup peers = resolver(shortHaul()).resolve("IST-JFK", EVERY_ROUTE);

		assertEquals(PeerGroupMode.ALL, peers.mode());
		assertEquals(EVERY_ROUTE.size(), peers.size());
	}

	@Test
	void fallsBackWhenAClassifiedRouteHasNoComparablePeer() {
		// The only leisure route. Comparing it against business traffic is a worse answer than
		// comparing it against everything, but either way the mode has to admit what happened.
		PeerGroup peers = resolver(shortHaul()).resolve("SAW-FRA", EVERY_ROUTE);

		assertEquals(PeerGroupMode.ALL, peers.mode());
		assertEquals(5, peers.size());
	}

	@Test
	void tooFewPeersIsReportedRatherThanGuessedAround() {
		PeerGroup peers = resolver(shortHaul()).resolve("IST-CDG", List.of("IST-CDG", "IST-LHR"));

		assertFalse(peers.isSufficient(),
				"a median over one route is not a baseline, and pretending otherwise invents leakage");
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private Map<String, RouteMeta> shortHaul() {
		return Map.of(
				"IST-LHR", meta("IST-LHR", RouteMeta.Market.MIXED),
				"IST-AMS", meta("IST-AMS", RouteMeta.Market.MIXED),
				"IST-CDG", meta("IST-CDG", RouteMeta.Market.MIXED),
				"IST-FRA", meta("IST-FRA", RouteMeta.Market.MIXED),
				"IST-MAD", meta("IST-MAD", RouteMeta.Market.MIXED),
				"SAW-FRA", meta("SAW-FRA", RouteMeta.Market.LEISURE));
	}

	private RouteMeta meta(String route, RouteMeta.Market market) {
		return new RouteMeta(route, RouteMeta.Haul.SHORT, market);
	}

	private PeerGroupResolver resolver(Map<String, RouteMeta> routes) {
		return new PeerGroupResolver(new RouteMetaRepository() {

			@Override
			public Optional<RouteMeta> findByRoute(String route) {
				return Optional.ofNullable(routes.get(route));
			}

			@Override
			public List<RouteMeta> findAll() {
				return List.copyOf(routes.values());
			}
		});
	}
}
