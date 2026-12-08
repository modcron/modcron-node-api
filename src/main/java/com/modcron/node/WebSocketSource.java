// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.net.URI;
import java.util.Map;

/**
 * The engine-provided WebSocket listener and client for triggers. Plugins never open their own
 * ports. Closing a registration closes its connections.
 */
public interface WebSocketSource {
  /**
   * Accepts WebSocket connections on a path of the HTTP listener for flows, relative to the
   * namespace (for example {@code /chat}, reached at {@code
   * ws://<host>:8081/hooks/<namespace>/chat}). A path is unique per namespace among WebSocket
   * paths; HTTP In may use the same path.
   *
   * @throws IllegalStateException if the path is already taken
   */
  Registration listen(String path, WebSocketHandler handler);

  /**
   * Connects out to a {@code ws:} or {@code wss:} URL. Returns at once; {@code opened} follows, or
   * {@code closed} with code 1006 if it cannot connect. The engine does not reconnect.
   *
   * @param headers extra headers for the opening request; may be empty
   */
  Registration connect(URI url, Map<String, String> headers, WebSocketHandler handler);

  /**
   * As {@link #connect(URI, Map, WebSocketHandler)}, for {@code wss://} checking the server's
   * certificate or not (since Node API 0.5): {@link TlsTrust#UNVERIFIED} only for a node whose type
   * says {@code skipsTlsChecks}.
   *
   * @throws NodeError in words when this node's type does not say it skips TLS checks
   */
  default Registration connect(
      URI url, Map<String, String> headers, WebSocketHandler handler, TlsTrust trust)
      throws NodeError {
    if (trust == TlsTrust.VERIFIED) return connect(url, headers, handler);
    throw new UnsupportedOperationException("This host gives no unverified TLS");
  }
}
