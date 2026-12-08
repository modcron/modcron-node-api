// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Set;
import java.util.function.UnaryOperator;
import tools.jackson.databind.JsonNode;

/**
 * Key-value data a node reads and writes between messages, at one level. Values are JSON and are
 * copied in and out.
 */
public interface Context {

  /** Who can see a value. */
  enum Level {
    NODE,
    FLOW,
    NAMESPACE,
    SERVER
  }

  /** The value, or null. */
  JsonNode get(String key);

  /**
   * Stores a value (null deletes it).
   *
   * @throws ContextFull (since 0.3) if it would take context past its share of the server's memory:
   *     nothing changed. Usually left uncaught, so the message goes to the node's error output
   */
  void set(String key, JsonNode value);

  void delete(String key);

  /**
   * Changes a value based on its current value, atomically. The function receives null if there is
   * no value, may run more than once, and returns null to delete. Returns the new value.
   *
   * @throws ContextFull (since 0.3) as {@link #set} does: nothing changed
   */
  JsonNode update(String key, UnaryOperator<JsonNode> change);

  Set<String> keys();
}
