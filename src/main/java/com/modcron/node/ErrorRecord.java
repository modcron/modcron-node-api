// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;
import tools.jackson.databind.JsonNode;

/**
 * Carried by a message that left by an error output: which node, what went wrong, when.
 *
 * @param details more than the words, as a small JSON object ({@link Outputs#error(Message,
 *     String, JsonNode)}), or null; since Node API 0.9
 */
public record ErrorRecord(
    String nodeId, String nodeName, String what, boolean crash, Instant at, JsonNode details) {

  /** Without details, as before Node API 0.9. */
  public ErrorRecord(String nodeId, String nodeName, String what, boolean crash, Instant at) {
    this(nodeId, nodeName, what, crash, at, null);
  }
}
