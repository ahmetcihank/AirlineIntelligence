package com.journey.ancillary.domain;

/** The DTD resolution an attach-rate report is cut at. */
public enum AttachRateGrouping {

	/** One cell per route x DTD band x product type — the readable, comparable default. */
	DTD_BAND,

	/** One cell per route x raw DTD x product type, for analysis and modelling. */
	DTD
}
