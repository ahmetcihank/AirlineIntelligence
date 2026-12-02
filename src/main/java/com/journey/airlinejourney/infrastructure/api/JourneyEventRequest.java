package com.journey.airlinejourney.infrastructure.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferPlacement;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

public class JourneyEventRequest {

	private String eventId;
	private String passengerId;
	private String journeyId;
	private String eventType;
	private Integer eventVersion;
	private Instant occurredAt;
	private Map<String, String> metadata;
	private FlightContextDto flightContext;
	private ChannelContextDto channelContext;

	public JourneyEvent toDomain() {
		validateRequiredFields();
		JourneyEventType type = JourneyEventType.valueOf(eventType);
		int version = eventVersion == null ? 1 : eventVersion;
		FlightContext fc = resolveFlightContext(type);
		ChannelContext cc = resolveChannelContext();

		return switch (type) {
			case FLIGHT_SEARCHED -> new FlightSearched(journeyId, passengerId,
					fc, cc, occurredAt, eventId, version);
			case OFFER_VIEWED -> new OfferViewed(journeyId, passengerId, offerContext(),
					fc, cc, occurredAt, eventId, version);
			case PRODUCT_ADDED_TO_BASKET -> new ProductAddedToBasket(journeyId, passengerId, productContext(),
					fc, cc, occurredAt, eventId, version);
			case PRODUCT_REMOVED_FROM_BASKET -> new ProductRemovedFromBasket(journeyId, passengerId,
					productContext(), fc, cc, occurredAt, eventId, version);
			case PAYMENT_FAILED -> new PaymentFailed(journeyId, passengerId, metadataValue("failureReason"),
					fc, cc, occurredAt, eventId, version);
			case CHECKOUT_ABANDONED -> new CheckoutAbandoned(journeyId, passengerId, metadataValue("reason"),
					fc, cc, occurredAt, eventId, version);
			case BOOKING_CREATED -> new BookingCreated(journeyId, passengerId, metadataValue("bookingReference"),
					offerContextOrNull(), fc, cc, occurredAt, eventId, version);
			// A display, not a decision: the producer only has to say which product was rendered.
			case ANCILLARY_OFFER_SHOWN -> new AncillaryOfferShown(journeyId, passengerId, productContext(),
					placement(), fc, cc, occurredAt, eventId, version);
		};
	}

	// Typed context resolution — typed fields take priority over metadata

	private FlightContext resolveFlightContext(JourneyEventType type) {
		if (flightContext != null) {
			return new FlightContext(
					flightContext.getFlightNumber(),
					flightContext.getOrigin(),
					flightContext.getDestination(),
					flightContext.getDepartureDate());
		}
		// Fallback: for FLIGHT_SEARCHED, try metadata (backward compat)
		if (type == JourneyEventType.FLIGHT_SEARCHED) {
			String origin = metadataValue("origin");
			String destination = metadataValue("destination");
			LocalDate depDate = localDate("departureDate");
			if (origin != null || destination != null || depDate != null) {
				return new FlightContext(metadataValue("flightNumber"), origin, destination, depDate);
			}
		}
		return null;
	}

	private ChannelContext resolveChannelContext() {
		if (channelContext != null && channelContext.getSalesChannel() != null) {
			try {
				SalesChannel sc = SalesChannel.valueOf(channelContext.getSalesChannel());
				return new ChannelContext(sc);
			} catch (IllegalArgumentException e) {
				return new ChannelContext(SalesChannel.UNKNOWN);
			}
		}
		// Fallback: try metadata
		String channelStr = metadataValue("salesChannel");
		if (channelStr != null && !channelStr.isBlank()) {
			try {
				return new ChannelContext(SalesChannel.valueOf(channelStr));
			} catch (IllegalArgumentException e) {
				return new ChannelContext(SalesChannel.UNKNOWN);
			}
		}
		return null;
	}

	// Getters and Setters

	public String getEventId() {
		return eventId;
	}

	public void setEventId(String eventId) {
		this.eventId = eventId;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public void setPassengerId(String passengerId) {
		this.passengerId = passengerId;
	}

	public String getJourneyId() {
		return journeyId;
	}

	public void setJourneyId(String journeyId) {
		this.journeyId = journeyId;
	}

	public String getEventType() {
		return eventType;
	}

	public void setEventType(String eventType) {
		this.eventType = eventType;
	}

	public Integer getEventVersion() {
		return eventVersion;
	}

	public void setEventVersion(Integer eventVersion) {
		this.eventVersion = eventVersion;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

	public void setOccurredAt(Instant occurredAt) {
		this.occurredAt = occurredAt;
	}

	public Map<String, String> getMetadata() {
		return metadata;
	}

	public void setMetadata(Map<String, String> metadata) {
		this.metadata = metadata;
	}

	public FlightContextDto getFlightContext() {
		return flightContext;
	}

	public void setFlightContext(FlightContextDto flightContext) {
		this.flightContext = flightContext;
	}

	public ChannelContextDto getChannelContext() {
		return channelContext;
	}

	public void setChannelContext(ChannelContextDto channelContext) {
		this.channelContext = channelContext;
	}

	// Private helpers

	private void validateRequiredFields() {
		rejectBlank(eventId, "eventId");
		rejectBlank(passengerId, "passengerId");
		rejectBlank(journeyId, "journeyId");
		rejectBlank(eventType, "eventType");
		if (occurredAt == null) {
			throw new IllegalArgumentException("occurredAt is required");
		}
	}

	private void rejectBlank(String value, String fieldName) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(fieldName + " is required");
		}
	}

	private String metadataValue(String key) {
		if (metadata == null) {
			return null;
		}
		return metadata.get(key);
	}

	private LocalDate localDate(String key) {
		String value = metadataValue(key);
		return value == null || value.isBlank() ? null : LocalDate.parse(value);
	}

	private BigDecimal decimal(String key) {
		String value = metadataValue(key);
		return value == null || value.isBlank() ? null : new BigDecimal(value);
	}

	private OfferContext offerContext() {
		return new OfferContext(metadataValue("offerId"), Optional.ofNullable(metadataValue("fareFamily")),
				Optional.ofNullable(metadataValue("cabin")), decimal("totalPrice"), metadataValue("currency"));
	}

	/** Null unless the producer actually sent offer details, so a booking without them is unchanged. */
	private OfferContext offerContextOrNull() {
		if (metadataValue("offerId") == null && metadataValue("fareFamily") == null
				&& metadataValue("cabin") == null) {
			return null;
		}
		return offerContext();
	}

	/** An unrecognised placement is recorded as UNKNOWN rather than rejecting the event. */
	private OfferPlacement placement() {
		String value = metadataValue("placement");
		if (value == null || value.isBlank()) {
			return OfferPlacement.UNKNOWN;
		}
		try {
			return OfferPlacement.valueOf(value.toUpperCase(java.util.Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			return OfferPlacement.UNKNOWN;
		}
	}

	private ProductContext productContext() {
		String productTypeValue = metadataValue("productType");
		ProductType productType = productTypeValue == null || productTypeValue.isBlank() ? null
				: ProductType.valueOf(productTypeValue);
		return new ProductContext(metadataValue("productId"), productType, metadataValue("nameOrCode"),
				decimal("price"), metadataValue("currency"));
	}

	// Nested DTOs for typed context deserialization

	public static class FlightContextDto {
		private String flightNumber;
		private String origin;
		private String destination;
		private LocalDate departureDate;

		public String getFlightNumber() { return flightNumber; }
		public void setFlightNumber(String flightNumber) { this.flightNumber = flightNumber; }
		public String getOrigin() { return origin; }
		public void setOrigin(String origin) { this.origin = origin; }
		public String getDestination() { return destination; }
		public void setDestination(String destination) { this.destination = destination; }
		public LocalDate getDepartureDate() { return departureDate; }
		public void setDepartureDate(LocalDate departureDate) { this.departureDate = departureDate; }
	}

	public static class ChannelContextDto {
		private String salesChannel;

		public String getSalesChannel() { return salesChannel; }
		public void setSalesChannel(String salesChannel) { this.salesChannel = salesChannel; }
	}
}
