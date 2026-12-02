package com.journey.ancillary.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Tunables for the ancillary read side.
 *
 * <p>The window is one setting rather than two so that what the API answers by default and what
 * the refresh derives findings from cannot drift apart. A dashboard showing thirty days beside an
 * overview summarising ninety is a bug nobody reports, because both halves look right.
 */
@Component
@ConfigurationProperties(prefix = "ancillary")
public class AncillaryProperties {

	/**
	 * How far back an unqualified request looks, and how far back findings are derived from.
	 *
	 * <p>Thirty days suits live traffic. A dataset whose events sit further in the past — a demo
	 * seeded around a fixed departure, a restored snapshot — needs a wider one, or every default
	 * answer comes back empty and correct.
	 */
	private int windowDays = 30;

	public int getWindowDays() {
		return windowDays;
	}

	public void setWindowDays(int windowDays) {
		if (windowDays <= 0) {
			throw new IllegalArgumentException("windowDays must be positive");
		}
		this.windowDays = windowDays;
	}
}
