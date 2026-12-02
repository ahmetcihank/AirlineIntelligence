package com.journey.ancillary.domain;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

/**
 * Which products a fare family already includes.
 *
 * <p>Reference data, not derived data: it comes from whoever defines the airline's fares, and
 * there is nothing in the event stream to infer it from. An empty catalogue is a valid state and
 * simply means nothing is ever classified as included — which inflates apparent leakage on
 * bag-inclusive fares, so it is worth saying out loud when it happens.
 */
public interface FareFamilyCatalog {

	boolean includes(String fareFamily, ProductType productType);

	/** A catalogue that includes nothing — the honest default when no fare data exists. */
	static FareFamilyCatalog empty() {
		return new FareFamilyCatalog() {

			@Override
			public boolean includes(String fareFamily, ProductType productType) {
				return false;
			}

			@Override
			public boolean isEmpty() {
				return true;
			}
		};
	}

	/** True when no fare family is configured at all, so callers can qualify what they report. */
	boolean isEmpty();
}
