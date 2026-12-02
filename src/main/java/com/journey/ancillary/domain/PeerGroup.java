package com.journey.ancillary.domain;

import java.util.List;

/**
 * The routes a given route is measured against, and how they were chosen.
 *
 * <p>The route itself is never in its own peer group. Including it would let a leaking route pull
 * its own baseline down towards itself and partly hide the very gap being measured.
 */
public record PeerGroup(String route, List<String> peers, PeerGroupMode mode) {

	/** Below this, a median says more about the sample than about the route. */
	public static final int MINIMUM_PEERS = 4;

	public PeerGroup {
		peers = peers == null ? List.of() : List.copyOf(peers);
	}

	public boolean isSufficient() {
		return peers.size() >= MINIMUM_PEERS;
	}

	public int size() {
		return peers.size();
	}
}
