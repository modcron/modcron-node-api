// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Listening on the network, for triggers ({@code host.sockets()}). Nodes never open ports: the
 * server's operator names the sockets flows may use (a port and TCP or UDP, open to some namespaces
 * or all), the server binds them when it starts, and a trigger listens on one by its name (a {@link
 * FieldKind#SOCKET} field). One node at a time listens on a socket.
 *
 * <p>When the operator allows it ({@code modcron.sockets.allow-any-port}), a node may instead name
 * a port of its own, in the same field: {@code "5140/tcp"} or {@code "5140/udp"}, optionally with
 * an address in front ({@code "127.0.0.1:5140/udp"}; by default the server's bind address). The
 * engine binds it when the node listens and lets it go when it stops; 1024 and up, not a port the
 * server or a named socket uses, one node per port and protocol. Pass the field's value as it is.
 *
 * <p>What arrives is given to the handler: for TCP one frame at a time, cut by the framing, from
 * each connection; for UDP one datagram at a time (the framing is not used). The handler emits
 * messages as any trigger does. When the flow cannot keep up, the engine stops reading a TCP
 * connection until it can (the sender is slowed, nothing is lost), and drops UDP datagrams, counted
 * and said in the node's alarm. Closing the registration, or the trigger stopping, closes its TCP
 * connections; the socket itself stays bound, and connections arriving meanwhile are accepted and
 * closed at once.
 */
@FunctionalInterface
public interface SocketSource {
  /**
   * Listens on the socket, with its own settings ({@link SocketOptions#DEFAULTS}).
   *
   * @param socket a socket's name, or a port of the node's own such as {@code "5140/tcp"}
   * @param framing how a TCP stream is cut into frames (ignored for UDP)
   * @throws NodeError in words if the server has no such socket, it is not open to this node's
   *     namespace, another node listens on it, or (a port of its own) ports of its own are not
   *     allowed on this server or the port is in use
   */
  Registration listen(String socket, Framing framing, SocketHandler handler) throws NodeError;

  /**
   * Listens on the socket, tightening its settings. Since Node API 0.6.
   *
   * @param options what this node asks beyond the socket's settings; only tighter is accepted
   * @throws NodeError in words as {@link #listen(String, Framing, SocketHandler)}, or when an
   *     option asks for more than the socket allows
   */
  default Registration listen(
      String socket, Framing framing, SocketOptions options, SocketHandler handler)
      throws NodeError {
    if (options != null && !options.equals(SocketOptions.DEFAULTS))
      throw new NodeError("This host cannot apply socket options.");
    return listen(socket, framing, handler);
  }

  /**
   * Takes the TCP connections arriving on the socket whole, for a node that speaks its own protocol
   * on them (an SSH server, say), where {@link #listen} would cut them into frames. The engine
   * still binds the socket, applies every rule {@code listen} does, accepts each connection, counts
   * it against {@code maxConnections} and charges it in the server's memory for connections (32 KiB
   * and {@code options.maxFrameBytes()}, here what one connection holds in the node's own buffers:
   * 64 KiB unless set) before the handler sees it; past either, it is closed at once and counted.
   * Each accepted connection goes to the handler on a virtual thread of its own. Since Node API
   * 0.6.
   *
   * @param socket a TCP socket's name, or a port of the node's own such as {@code "2222/tcp"}
   * @throws NodeError in words as {@link #listen}, or for a UDP socket
   */
  default Registration accept(String socket, SocketOptions options, ConnectionHandler handler)
      throws NodeError {
    throw new NodeError("This host cannot hand over connections.");
  }
}
