// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Who sent what arrived on a socket: for TCP one open connection, for UDP the sender of one
 * datagram.
 */
public interface SocketPeer {
  /**
   * An id for the TCP connection, unique while the server runs, or for the UDP sender: put it in
   * the message, and a node later in the flow finds the peer again with {@link Network#peer}.
   */
  String id();

  /** The sender's address, such as {@code 192.168.1.20}. */
  String address();

  /** The sender's port. */
  int port();

  /** Whether this is a TCP connection (else a UDP sender). */
  boolean tcp();

  /**
   * Sends bytes back as they are: on the TCP connection (no framing is added), or as one UDP
   * datagram to the sender. Waits at most 30 s for a slow TCP peer. May be called from any node's
   * thread, also while the next frame is being read; one write at a time.
   *
   * @throws NodeError in words if the connection is closed ("The connection to … is closed."), the
   *     time passes, or a datagram is larger than {@link Network#MAX_DATAGRAM_BYTES}
   */
  void send(byte[] bytes) throws NodeError;

  /**
   * Closes the TCP connection now (the peer sees it closed); for UDP nothing happens. A send after
   * it is refused in words. Since Node API 0.6.
   */
  default void close() {
    throw new UnsupportedOperationException("This host cannot close a connection.");
  }
}
