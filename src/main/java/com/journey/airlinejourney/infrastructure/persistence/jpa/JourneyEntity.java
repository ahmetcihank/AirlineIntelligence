package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "journey")
public class JourneyEntity {

	@Id
	@Column(name = "journey_id")
	private String journeyId;

	@Column(name = "passenger_id")
	private String passengerId;

	@Column(name = "flight_number")
	private String flightNumber;

	private String origin;

	private String destination;

	@Column(name = "departure_date")
	private LocalDate departureDate;

	@Enumerated(EnumType.STRING)
	@Column(name = "sales_channel")
	private SalesChannel salesChannel;

	@Column(name = "product_id")
	private String productId;

	@Enumerated(EnumType.STRING)
	@Column(name = "product_type")
	private ProductType productType;

	@Column(name = "product_name_or_code")
	private String productNameOrCode;

	@Column(name = "product_price")
	private BigDecimal productPrice;

	@Column(name = "product_currency")
	private String productCurrency;

	@Column(name = "started_at")
	private Instant startedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "current_stage")
	private JourneyStage currentStage;

	@Enumerated(EnumType.STRING)
	@Column(name = "basket_status")
	private BasketStatus basketStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "payment_status")
	private PaymentStatus paymentStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "booking_status")
	private BookingStatus bookingStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "last_event_type")
	private JourneyEventType lastEventType;

	@Column(name = "last_event_time")
	private Instant lastEventTime;

	@Column(name = "updated_at")
	private Instant updatedAt;

	/**
	 * The fare the passenger is on. Read by {@code journey_product_outcome} to decide whether an
	 * ancillary was ever theirs to buy — a bag included in the fare is not a missed sale — so a
	 * journey left without one makes every bag-inclusive booking look like leakage.
	 */
	@Column(name = "fare_family")
	private String fareFamily;

	@Column(name = "cabin")
	private String cabin;

	@Column(name = "last_ancillary_offer_at")
	private Instant lastAncillaryOfferAt;

	protected JourneyEntity() {
	}

	public String getFareFamily() {
		return fareFamily;
	}

	public void setFareFamily(String fareFamily) {
		this.fareFamily = fareFamily;
	}

	public String getCabin() {
		return cabin;
	}

	public void setCabin(String cabin) {
		this.cabin = cabin;
	}

	public Instant getLastAncillaryOfferAt() {
		return lastAncillaryOfferAt;
	}

	public void setLastAncillaryOfferAt(Instant lastAncillaryOfferAt) {
		this.lastAncillaryOfferAt = lastAncillaryOfferAt;
	}

	public String getJourneyId() {
		return journeyId;
	}

	public void setJourneyId(String journeyId) {
		this.journeyId = journeyId;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public void setPassengerId(String passengerId) {
		this.passengerId = passengerId;
	}

	public String getFlightNumber() {
		return flightNumber;
	}

	public void setFlightNumber(String flightNumber) {
		this.flightNumber = flightNumber;
	}

	public String getOrigin() {
		return origin;
	}

	public void setOrigin(String origin) {
		this.origin = origin;
	}

	public String getDestination() {
		return destination;
	}

	public void setDestination(String destination) {
		this.destination = destination;
	}

	public LocalDate getDepartureDate() {
		return departureDate;
	}

	public void setDepartureDate(LocalDate departureDate) {
		this.departureDate = departureDate;
	}

	public SalesChannel getSalesChannel() {
		return salesChannel;
	}

	public void setSalesChannel(SalesChannel salesChannel) {
		this.salesChannel = salesChannel;
	}

	public String getProductId() {
		return productId;
	}

	public void setProductId(String productId) {
		this.productId = productId;
	}

	public ProductType getProductType() {
		return productType;
	}

	public void setProductType(ProductType productType) {
		this.productType = productType;
	}

	public String getProductNameOrCode() {
		return productNameOrCode;
	}

	public void setProductNameOrCode(String productNameOrCode) {
		this.productNameOrCode = productNameOrCode;
	}

	public BigDecimal getProductPrice() {
		return productPrice;
	}

	public void setProductPrice(BigDecimal productPrice) {
		this.productPrice = productPrice;
	}

	public String getProductCurrency() {
		return productCurrency;
	}

	public void setProductCurrency(String productCurrency) {
		this.productCurrency = productCurrency;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public void setStartedAt(Instant startedAt) {
		this.startedAt = startedAt;
	}

	public JourneyStage getCurrentStage() {
		return currentStage;
	}

	public void setCurrentStage(JourneyStage currentStage) {
		this.currentStage = currentStage;
	}

	public BasketStatus getBasketStatus() {
		return basketStatus;
	}

	public void setBasketStatus(BasketStatus basketStatus) {
		this.basketStatus = basketStatus;
	}

	public PaymentStatus getPaymentStatus() {
		return paymentStatus;
	}

	public void setPaymentStatus(PaymentStatus paymentStatus) {
		this.paymentStatus = paymentStatus;
	}

	public BookingStatus getBookingStatus() {
		return bookingStatus;
	}

	public void setBookingStatus(BookingStatus bookingStatus) {
		this.bookingStatus = bookingStatus;
	}

	public JourneyEventType getLastEventType() {
		return lastEventType;
	}

	public void setLastEventType(JourneyEventType lastEventType) {
		this.lastEventType = lastEventType;
	}

	public Instant getLastEventTime() {
		return lastEventTime;
	}

	public void setLastEventTime(Instant lastEventTime) {
		this.lastEventTime = lastEventTime;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}
}
