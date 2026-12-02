package com.journey.ancillary.domain;

import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

/**
 * One journey's ancillary story, for its detail page.
 *
 * <p>The same classification the bucket counts in aggregate, readable for a single passenger —
 * which is what makes an aggregate finding checkable: "this route loses money because people drop
 * the bag" should be confirmable by opening one journey and seeing it happen.
 */
public interface JourneyProductOutcomeRepository {

	/** Empty when the journey never booked, since an unbooked journey has no ancillary outcome. */
	Map<ProductType, AncillaryOutcome> findByJourneyId(String journeyId);
}
