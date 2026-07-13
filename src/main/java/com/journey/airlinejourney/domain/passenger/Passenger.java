package com.journey.airlinejourney.domain.passenger;

import java.util.Objects;
import java.util.Optional;

public class Passenger {
	private final String passengerId;
	private String customerId;
	private String loyaltyTier;
	private String knownPreferences;

	public Passenger(String passengerId, String customerId, String loyaltyTier, String knownPreferences) {
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		this.passengerId = passengerId;
		this.customerId = customerId;
		this.loyaltyTier = loyaltyTier;
		this.knownPreferences = knownPreferences;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public Optional<String> getCustomerId() {
		return Optional.ofNullable(customerId);
	}

	public Optional<String> getLoyaltyTier() {
		return Optional.ofNullable(loyaltyTier);
	}

	public Optional<String> getKnownPreferences() {
		return Optional.ofNullable(knownPreferences);
	}

	// Domain Behaviors
	public void updateLoyaltyTier(String newTier) {
		this.loyaltyTier = newTier;
	}

	public void addPreference(String preference) {
		if (preference == null || preference.isBlank()) {
			return;
		}
		if (this.knownPreferences == null || this.knownPreferences.isBlank()) {
			this.knownPreferences = preference;
		} else {
			this.knownPreferences = this.knownPreferences + ", " + preference;
		}
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;
		if (o == null || getClass() != o.getClass()) return false;
		Passenger passenger = (Passenger) o;
		return Objects.equals(passengerId, passenger.passengerId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(passengerId);
	}

	@Override
	public String toString() {
		return "Passenger{" +
				"passengerId='" + passengerId + '\'' +
				", customerId='" + customerId + '\'' +
				", loyaltyTier='" + loyaltyTier + '\'' +
				", knownPreferences='" + knownPreferences + '\'' +
				'}';
	}
}
