// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.channels.SocketChannel;

/**
 * A TCP connection the engine accepted and counted for a node ({@link SocketSource#accept}). The
 * node reads and writes the channel itself; the engine closes it when the handler returns, and when
 * the node stops, is disabled or reset, or the server stops (a blocked read then ends). Since Node
 * API 0.6.
 */
public interface AcceptedConnection {
  /**
   * Who connected: its id, address and port, and {@link SocketPeer#close()}. {@link
   * SocketPeer#send} is refused in words: the node writes the channel itself.
   */
  SocketPeer peer();

  /** The connection, blocking, already accepted. Reads and writes from two threads are fine. */
  SocketChannel channel();
}
