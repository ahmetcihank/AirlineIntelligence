package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;

/**
 * PostgreSQL-backed {@link JourneyRepository}. Maps between the {@link Journey} aggregate and
 * {@link JourneyEntity}, rehydrating the aggregate through {@link Journey#rehydrate}.
 */
public class JpaJourneyRepository implements JourneyRepository {

	private final JourneyJpaRepository jpaRepository;

	public JpaJourneyRepository(JourneyJpaRepository jpaRepository) {
		this.jpaRepository = jpaRepository;
	}

	@Override
	public Optional<Journey> findByJourneyId(String journeyId) {
		return jpaRepository.findById(journeyId).map(this::toDomain);
	}

	@Override
	public List<Journey> findAllOrderedByUpdatedAtDesc() {
		return jpaRepository.findByOrderByUpdatedAtDescJourneyIdAsc().stream().map(this::toDomain).toList();
	}

	@Override
	public Journey save(Journey journey) {
		jpaRepository.save(toEntity(journey));
		return journey;
	}

	@Override
	public long count() {
		return jpaRepository.count();
	}

	private Journey toDomain(JourneyEntity entity) {
		FlightContext flightContext = null;
		if (entity.getFlightNumber() != null || entity.getOrigin() != null
				|| entity.getDestination() != null || entity.getDepartureDate() != null) {
			flightContext = new FlightContext(entity.getFlightNumber(), entity.getOrigin(),
					entity.getDestination(), entity.getDepartureDate());
		}

		ChannelContext channelContext = entity.getSalesChannel() == null
				? null : new ChannelContext(entity.getSalesChannel());

		ProductContext productContext = null;
		if (entity.getProductId() != null || entity.getProductType() != null
				|| entity.getProductNameOrCode() != null || entity.getProductPrice() != null
				|| entity.getProductCurrency() != null) {
			productContext = new ProductContext(entity.getProductId(), entity.getProductType(),
					entity.getProductNameOrCode(), entity.getProductPrice(), entity.getProductCurrency());
		}

		return Journey.rehydrate(entity.getJourneyId(), entity.getPassengerId(), flightContext, channelContext,
				productContext, entity.getStartedAt(), entity.getCurrentStage(), entity.getBasketStatus(),
				entity.getPaymentStatus(), entity.getBookingStatus(), entity.getLastEventType(),
				entity.getLastEventTime(), entity.getUpdatedAt(), entity.getFareFamily(),
				entity.getCabin(), entity.getLastAncillaryOfferAt());
	}

	private JourneyEntity toEntity(Journey journey) {
		JourneyEntity entity = jpaRepository.findById(journey.getJourneyId()).orElseGet(JourneyEntity::new);
		entity.setJourneyId(journey.getJourneyId());
		entity.setPassengerId(journey.getPassengerId());

		journey.getFlightContext().ifPresentOrElse(ctx -> {
			entity.setFlightNumber(ctx.flightNumber());
			entity.setOrigin(ctx.origin());
			entity.setDestination(ctx.destination());
			entity.setDepartureDate(ctx.departureDate());
		}, () -> {
			entity.setFlightNumber(null);
			entity.setOrigin(null);
			entity.setDestination(null);
			entity.setDepartureDate(null);
		});

		entity.setSalesChannel(journey.getChannelContext().map(ChannelContext::salesChannel).orElse(null));

		journey.getLastProductContext().ifPresentOrElse(ctx -> {
			entity.setProductId(ctx.productId());
			entity.setProductType(ctx.productType());
			entity.setProductNameOrCode(ctx.nameOrCode());
			entity.setProductPrice(ctx.price());
			entity.setProductCurrency(ctx.currency());
		}, () -> {
			entity.setProductId(null);
			entity.setProductType(null);
			entity.setProductNameOrCode(null);
			entity.setProductPrice(null);
			entity.setProductCurrency(null);
		});

		entity.setStartedAt(journey.getStartedAt());
		entity.setCurrentStage(journey.getCurrentStage());
		entity.setBasketStatus(journey.getBasketStatus());
		entity.setPaymentStatus(journey.getPaymentStatus());
		entity.setBookingStatus(journey.getBookingStatus());
		entity.setLastEventType(journey.getLastEventType());
		entity.setLastEventTime(journey.getLastEventTime());
		entity.setUpdatedAt(journey.getUpdatedAt());
		// Only ever set, never cleared: the aggregate leaves these null until an event supplies
		// them, and overwriting a known fare with a null would silently void the outcome layer's
		// one piece of non-derived input.
		journey.getFareFamily().ifPresent(entity::setFareFamily);
		journey.getCabin().ifPresent(entity::setCabin);
		journey.getLastAncillaryOfferAt().ifPresent(entity::setLastAncillaryOfferAt);
		return entity;
	}
}
