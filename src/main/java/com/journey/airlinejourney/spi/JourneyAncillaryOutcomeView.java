package com.journey.airlinejourney.spi;

import java.util.Map;

/**
 * What happened to each ancillary product on a single journey.
 *
 * <p>Implemented by the ancillary module. Lets a journey detail page show the same classification
 * the aggregate numbers are built from, which is what makes an aggregate claim checkable: "this
 * route leaks because passengers drop the bag" should be verifiable by opening one journey.
 */
public interface JourneyAncillaryOutcomeView {

	/**
	 * @return product type name to outcome name, or an empty map when the journey never booked and
	 *         so has no ancillary outcome to report
	 */
	Map<String, String> outcomesFor(String journeyId);
}
