package com.journey.ancillary.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Picks the routes a route is compared against.
 *
 * <p>Falls back to "everything else" whenever the classification cannot answer — no route metadata
 * at all, or none for this particular route. A wrong-looking baseline that announces itself is
 * more useful than no number, and {@link PeerGroup#mode()} carries that announcement all the way
 * to the API.
 */
public class PeerGroupResolver {

	private final RouteMetaRepository routeMetaRepository;

	public PeerGroupResolver(RouteMetaRepository routeMetaRepository) {
		this.routeMetaRepository = routeMetaRepository;
	}

	/**
	 * @param route     the route being measured
	 * @param candidates every route present in the data, including {@code route} itself
	 */
	public PeerGroup resolve(String route, Collection<String> candidates) {
		List<String> others = new ArrayList<>();
		for (String candidate : candidates) {
			if (!candidate.equals(route)) {
				others.add(candidate);
			}
		}

		Optional<RouteMeta> meta = routeMetaRepository.findByRoute(route);
		if (meta.isEmpty()) {
			return new PeerGroup(route, others, PeerGroupMode.ALL);
		}

		List<String> comparable = new ArrayList<>();
		for (String candidate : others) {
			routeMetaRepository.findByRoute(candidate)
					.filter(meta.get()::comparableTo)
					.ifPresent(peer -> comparable.add(candidate));
		}
		// A classified route with no classified peers is no better off than an unclassified one.
		if (comparable.isEmpty()) {
			return new PeerGroup(route, others, PeerGroupMode.ALL);
		}
		return new PeerGroup(route, comparable, PeerGroupMode.ROUTE_META);
	}
}
