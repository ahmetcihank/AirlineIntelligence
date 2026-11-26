package com.journey.ancillary.application;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Window-wide roll-up for one product type: how many bookings took it, and at what rate across
 * every cell in the report.
 */
public record ProductTypeTotal(long attachedBookings, Optional<BigDecimal> attachRate) {
}
