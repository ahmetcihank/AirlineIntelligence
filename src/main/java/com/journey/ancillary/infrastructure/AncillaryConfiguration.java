package com.journey.ancillary.infrastructure;

import com.journey.ancillary.domain.AncillaryActionPolicy;
import com.journey.ancillary.domain.AncillaryBucketCalculator;
import com.journey.ancillary.domain.PeerGroupResolver;
import com.journey.ancillary.domain.RouteMetaRepository;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Profile-agnostic wiring for the ancillary module. Adapter selection lives in the profile-specific
 * configurations next to this one.
 */
@Configuration
class AncillaryConfiguration {

	/**
	 * Stateless and shared. It is the reference implementation of the attach-rate metric: the
	 * in-memory profile runs it per request, and the PostgreSQL view is checked against it.
	 */
	@Bean
	AncillaryBucketCalculator ancillaryBucketCalculator() {
		return new AncillaryBucketCalculator();
	}

	@Bean
	PeerGroupResolver peerGroupResolver(RouteMetaRepository routeMetaRepository) {
		return new PeerGroupResolver(routeMetaRepository);
	}

	@Bean
	AncillaryActionPolicy ancillaryActionPolicy() {
		return new AncillaryActionPolicy();
	}
}
