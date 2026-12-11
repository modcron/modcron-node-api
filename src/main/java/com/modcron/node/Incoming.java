// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * A message arriving from another server or an app, with where it has been (since Node API 0.10):
 * what a trigger hands {@link TriggerHost#newMessage(Incoming)} to bring it in as it came, then
 * emits as any message ({@link TriggerHost#emit}, {@link TriggerHost#emitHeld}). The message gets a
 * new id of this server's and keeps the trace; its attachments are added to the message made, with
 * {@link Message#withAttachment}.
 *
 * @param traceId the trace it belongs to, as the other side gave it: 1 to 64 letters, digits,
 *     {@code -}, {@code _} or {@code .}
 * @param payload its payload
 * @param tags its tags
 * @param priority 0 to 9
 * @param history where it has been, oldest first: at least one entry, each naming the server (or
 *     app) it was made on ({@link Hop#serverId()}: 1 to 64 letters, digits, {@code -}, {@code _} or
 *     {@code .}) and with its time; an entry's attachments are not brought in (the message's own
 *     are)
 *     <p>What comes from outside is bounded: each name, id, node type, output and tag at most 200
 *     characters, at most 100 tags on the message and on each entry.
 */
public record Incoming(
    String traceId, JsonNode payload, Set<String> tags, int priority, List<Hop> history) {
  public Incoming {
    tags = tags == null ? Set.of() : Set.copyOf(tags);
    history = history == null ? List.of() : List.copyOf(history);
  }
}
