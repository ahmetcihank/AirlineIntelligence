package com.journey.ancillary.infrastructure;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AncillaryTrackingConfig;
import com.journey.ancillary.domain.FareFamilyCatalog;
import com.journey.ancillary.domain.RouteMeta;
import com.journey.ancillary.domain.RouteMetaRepository;

/**
 * The reference data the PostgreSQL profile keeps in {@code fare_family_includes},
 * {@code route_meta} and {@code app_config}, held in memory instead.
 *
 * <p>One class for all three because they share a lifecycle: none of it is derived from events,
 * all of it is written once at startup, and in the in-memory profile there is nowhere else for it
 * to live. Empty is a valid state and the one a bare development run starts in.
 */
public class InMemoryAncillaryReferenceData
		implements FareFamilyCatalog, RouteMetaRepository, AncillaryTrackingConfig {

	private final Map<String, Set<ProductType>> fareFamilies = new ConcurrentHashMap<>();
	private final Map<String, RouteMeta> routes = new ConcurrentHashMap<>();
	private volatile Instant offerTrackingSince = Instant.EPOCH;

	// --- FareFamilyCatalog --------------------------------------------------------------------------

	@Override
	public boolean includes(String fareFamily, ProductType productType) {
		if (fareFamily == null || productType == null) {
			return false;
		}
		return fareFamilies.getOrDefault(fareFamily, Set.of()).contains(productType);
	}

	@Override
	public boolean isEmpty() {
		return fareFamilies.isEmpty();
	}

	public void defineFareFamily(String fareFamily, ProductType... included) {
		fareFamilies.put(fareFamily, included.length == 0
				? EnumSet.noneOf(ProductType.class)
				: EnumSet.copyOf(List.of(included)));
	}

	// --- RouteMetaRepository ------------------------------------------------------------------------

	@Override
	public Optional<RouteMeta> findByRoute(String route) {
		return Optional.ofNullable(routes.get(route));
	}

	@Override
	public List<RouteMeta> findAll() {
		return List.copyOf(new ArrayList<>(routes.values()));
	}

	public void defineRoute(RouteMeta meta) {
		routes.put(meta.route(), meta);
	}

	// --- AncillaryTrackingConfig --------------------------------------------------------------------

	@Override
	public Instant offerTrackingSince() {
		return offerTrackingSince;
	}

	public void setOfferTrackingSince(Instant since) {
		this.offerTrackingSince = since == null ? Instant.EPOCH : since;
	}

	/** Drops everything, so a reseed does not inherit the previous run's fares and routes. */
	public void clear() {
		fareFamilies.clear();
		routes.clear();
		offerTrackingSince = Instant.EPOCH;
	}
}
