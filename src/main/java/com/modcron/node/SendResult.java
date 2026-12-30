// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * What became of a frame given to a WebSocket connection ({@link WebSocketConnection#trySend} and
 * {@link WebSocketSender#trySend}).
 *
 * @since 0.25
 */
public enum SendResult {
  /** Taken: it waits for the connection and goes out in order. No promise that it arrives. */
  QUEUED,
  /**
   * Not taken: there is no such open connection, or it was closed now because the other side did not
   * read what was sent to it.
   */
  NOT_OPEN,
  /**
   * Not taken, and the connection is still open: the server has no memory for the frame now. A
   * smaller frame may fit, or the same one later. What the operator can raise is {@code
   * modcron.connections.memory} for a connection made out, and {@code modcron.http.in-flight-bytes}
   * for that of a client connected to the server; a node that has only the connection's id names
   * both.
   */
  NO_ROOM
}
