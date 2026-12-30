// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Receives the events of WebSocket connections, on engine threads. Like every trigger callback it
 * should only build a message and emit it.
 *
 * <p>The events of one connection arrive one at a time, in order; a close from this side is told at
 * the latest 2 s after it, even if the node is still at a message. So do not wait inside a message
 * for {@link #closed}.
 */
public interface WebSocketHandler {
  /**
   * The close code a connection made out reports when the server refused it, or dropped it, for
   * want of memory: too many outbound WebSocket connections for this server's memory (the reason
   * says so and names the setting, {@code modcron.connections.memory}). Never sent on the wire. A
   * node that reconnects should back off (heap shares).
   */
  int REFUSED_BY_SERVER = 4013;

  /** A connection opened. */
  default void opened(WebSocketConnection connection) {}

  /** A whole text message arrived. */
  void text(WebSocketConnection connection, String text);

  /** A whole binary message arrived. */
  default void binary(WebSocketConnection connection, byte[] data) {}

  /**
   * The connection closed, or a connection made out could not be opened (code 1006 with the
   * reason).
   */
  default void closed(WebSocketConnection connection, int code, String reason) {}
}
