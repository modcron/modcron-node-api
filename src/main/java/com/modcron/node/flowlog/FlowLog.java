// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.flowlog;

import tools.jackson.databind.JsonNode;

/**
 * A log a node writes to (since Node API 0.27): what flows did, entry after entry ("Order 1042
 * received"), kept by the server and shared by every flow that names the log. Not the node log
 * ({@link com.modcron.node.NodeHost#log}), which is what a node says of its own work. A node gets
 * one from {@link com.modcron.node.NodeHost#flowLog}, only for a name its {@link
 * com.modcron.node.FieldKind#FLOW_LOG} fields hold.
 *
 * <p>Every refusal is a {@link FlowLogRefused} in words, so a node that leaves it uncaught sends
 * the message to its error output with a reason a person can act on. An entry the log refuses is
 * not written, whole or in part.
 */
public interface FlowLog {

  /**
   * The log's name as the node's field holds it: {@code signups} for a log of the node's
   * namespace, {@code server/signups} for a log of the server.
   */
  String name();

  /**
   * Adds an entry; the server gives it its time and its number.
   *
   * <ul>
   *   <li>A Text log takes a text as it is, and any other value as its JSON on one line. A text
   *       with line breaks is one entry and is read back with them; in the log's file it is one
   *       line, each break written as {@code \n}.
   *   <li>A JSON log takes an object. Anything else is refused ({@code ENTRY_REFUSED}): whoever
   *       reads the log finds fields in every entry.
   * </ul>
   *
   * <p>When it returns, the entry is written as the log's Writes setting says: on disk already
   * (Safe), on disk within a second (Fast), or in memory only.
   *
   * <p>Any of the node's threads may call this, a trigger's own ones too. Of two entries in a log
   * the later one has the higher number, so what one thread writes stays in that order; entries of
   * other nodes may come between.
   *
   * <p>In a simulated run nothing is written, but {@code ENTRY_REFUSED} is thrown as in a real one.
   *
   * @param entry the entry, at most 256 KB (262,144 bytes) as JSON in UTF-8; null is refused
   */
  void write(JsonNode entry) throws FlowLogRefused;
}
