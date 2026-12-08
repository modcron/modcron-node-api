// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;

/**
 * What a listening node asks of its socket, beyond what the server's operator set. A node may only
 * tighten: a value above the socket's own setting (or the engine's cap) is refused in words when it
 * listens. Zero or null for a value means the socket's own setting.
 *
 * @param maxFrameBytes the largest TCP frame read; a peer sending more is cut off. The socket's own
 *     is {@code modcron.sockets.<name>.max-frame-bytes} (64 KiB unless the operator raised it), or
 *     64 KiB on a port of the node's own; at most 1 MiB. Each open TCP connection is charged 32 KiB
 *     and this much in the server's connections share.
 * @param idleClose how long a TCP connection may stay silent before the engine closes it; null for
 *     never
 * @param maxConnections the most TCP connections open at once; the socket's own is {@code
 *     modcron.sockets.<name>.max-connections} (100), or 100 on a port of the node's own
 */
public record SocketOptions(int maxFrameBytes, Duration idleClose, int maxConnections) {
  /** The socket's own settings throughout. */
  public static final SocketOptions DEFAULTS = new SocketOptions(0, null, 0);

  public SocketOptions {
    if (maxFrameBytes < 0) throw new IllegalArgumentException("maxFrameBytes must be 0 or more");
    if (maxConnections < 0) throw new IllegalArgumentException("maxConnections must be 0 or more");
    if (idleClose != null && (idleClose.isNegative() || idleClose.isZero()))
      throw new IllegalArgumentException("idleClose must be above zero, or null for never");
  }

  public SocketOptions withMaxFrameBytes(int bytes) {
    return new SocketOptions(bytes, idleClose, maxConnections);
  }

  public SocketOptions withIdleClose(Duration d) {
    return new SocketOptions(maxFrameBytes, d, maxConnections);
  }

  public SocketOptions withMaxConnections(int n) {
    return new SocketOptions(maxFrameBytes, idleClose, n);
  }
}
