// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** What a trigger does with what arrives on a socket it listens on ({@link SocketSource}). */
public interface SocketHandler {
  /**
   * A TCP frame or a UDP datagram arrived. Emit what it means; a call that throws is logged and the
   * connection stays open.
   *
   * @param from who sent it
   */
  void received(SocketPeer from, byte[] frame);

  /** A TCP connection opened (not called for UDP). */
  default void opened(SocketPeer peer) {}

  /** A TCP connection closed, by the peer or the engine (not called for UDP). */
  default void closed(SocketPeer peer) {}
}
