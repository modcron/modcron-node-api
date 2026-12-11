// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;
import java.util.Map;

/**
 * What a running service instance says of itself ({@link ServiceEndpoint#state}, {@link
 * ServiceLink#state}), shown per service in the services' status beside the engine's own figures: a
 * short state word, since when, and counts of its own ("sent", "acked", "waiting"). Since Node API
 * 0.10.
 *
 * @param state one word, [a-z][a-z0-9-]*, at most 24 characters ("up", "down", "pairing"); another
 *     is shown as "unknown"
 * @param since when it took that state, or null
 * @param counts at most 16, each named [a-z][a-zA-Z0-9-]*, at most 32 characters; the rest, and
 *     badly named ones, are left out
 */
public record ServiceState(String state, Instant since, Map<String, Long> counts) {
  public ServiceState {
    counts = counts == null ? Map.of() : Map.copyOf(counts);
  }

  /** A state with no counts. */
  public static ServiceState of(String state, Instant since) {
    return new ServiceState(state, since, Map.of());
  }
}
