package com.journey.ancillary.domain;

/** What a leaking cell is diagnosed as. One per dominant reason. */
public enum AncillaryInsightType {

	/** Most non-buyers never saw the offer. A placement problem, not a pricing one. */
	ANCILLARY_VISIBILITY_GAP,

	/** They saw it and walked past. Price or presentation. */
	ANCILLARY_LOW_INTEREST,

	/** They picked it up and put it back. The price was the moment they changed their mind. */
	ANCILLARY_PRICE_RESISTANCE,

	/** They wanted it until the payment failed. The intent survives; the checkout did not. */
	ANCILLARY_PAYMENT_DROP,

	/** Real leakage with no single explanation; needs a person to look. */
	ANCILLARY_LEAKAGE
}
