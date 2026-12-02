package com.journey.ancillary.domain;

import java.util.List;
import java.util.Optional;

/**
 * Route classification used to build peer groups. An empty repository is a supported state: the
 * leakage report then compares every route against every other and says so, rather than silently
 * pretending the comparison is like-for-like.
 */
public interface RouteMetaRepository {

	Optional<RouteMeta> findByRoute(String route);

	List<RouteMeta> findAll();
}
