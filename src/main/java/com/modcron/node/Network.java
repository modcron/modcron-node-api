// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * TCP and UDP for nodes ({@code host.network()}): nodes never open sockets of their own. The engine
 * opens them, counts them, keeps every wait within a time limit and closes them when the node
 * stops. In a test run (simulate) nothing is connected or sent: each call throws {@link
 * NotWhenSimulating}.
 */
public interface Network {

  /**
   * Opens a TCP connection. The node type must declare it in {@code connections(config)} as {@link
   * ConnectionNeed#tcp(String, int, boolean)} with the same host, port and TLS, so the deploy
   * counts it.
   *
   * @throws ConnectionsFull if the server's memory for connections is used up
   * @throws NodeError in words if it cannot connect within the time limit, the address is not
   *     allowed on this server, or the name does not resolve
   */
  TcpConnection connect(String host, int port, TcpOptions options) throws NodeError;

  /**
   * As {@link #connect(String, int, TcpOptions)}, with TLS checking the server's certificate or not
   * (since Node API 0.5): {@link TlsTrust#UNVERIFIED} only for a node whose type says {@code
   * skipsTlsChecks}; it matters only with {@code options.tls()}.
   *
   * @throws NodeError as above, and in words when this node's type does not say it skips TLS checks
   */
  default TcpConnection connect(String host, int port, TcpOptions options, TlsTrust trust)
      throws NodeError {
    if (trust == TlsTrust.VERIFIED) return connect(host, port, options);
    throw new UnsupportedOperationException("This host gives no unverified TLS");
  }

  /**
   * Sends one UDP datagram; no answer is awaited and delivery is not known.
   *
   * @throws NodeError in words if it is larger than {@link #MAX_DATAGRAM_BYTES}, the address is not
   *     allowed on this server, or the name does not resolve
   */
  void sendUdp(String host, int port, byte[] datagram) throws NodeError;

  /**
   * The sender of something a trigger received on one of the server's named sockets, by the id it
   * was given ({@link SocketPeer#id()}), to answer it later in the flow: a TCP connection while it
   * is open, or a UDP sender. A trigger puts the id in its message (plain data, so it survives
   * splitting, joining and the log); the node answering asks for it here. Only connections of this
   * node's namespace are found.
   *
   * @throws NodeError "That connection is no longer open." when it is closed, gone, or from before
   *     a restart
   */
  default SocketPeer peer(String id) throws NodeError {
    throw new NodeError("That connection is no longer open.");
  }

  /** The largest UDP datagram over IPv4: 65,507 bytes. */
  int MAX_DATAGRAM_BYTES = 65_507;
}
