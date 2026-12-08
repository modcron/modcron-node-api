// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * One long-lived connection a node of a given config holds while it runs (since 0.3): what a
 * node type declares in {@code connections(config)} and what it opens with {@code
 * host.connections().open(need)}, so the deploy's estimate and the charge are one thing.
 *
 * <p>Needs with the same {@code what} and {@code key} are one connection, server-wide: the deploy
 * counts it once however many nodes declare it, and the engine gives the nodes that open it one
 * place in the server's connections share (an MQTT client several nodes use). So key it by what
 * identifies the connection (an MQTT client by its broker's settings, read from the services the
 * config names), not by a name the config gives it.
 *
 * @param key what makes two needs one connection: opaque, never shown, never a secret (use a hash
 *     of what identifies the connection, such as the broker, client id and user name)
 * @param what what the connection is, in a word: {@code "mqtt"}, {@link #OUTBOUND_WEBSOCKET}, or
 *     the plugin's own word
 * @param bytes what the connection holds while open, measured
 * @param platformThreads the platform threads its client runs (0 for none)
 */
public record ConnectionNeed(String key, String what, long bytes, int platformThreads) {

  /** The word for a WebSocket connection a node makes out (the engine opens it). */
  public static final String OUTBOUND_WEBSOCKET = "outbound-ws";

  /** What an open outbound WebSocket is charged (measured). */
  public static final long OUTBOUND_WEBSOCKET_BYTES = 100 * 1024;

  /** What an open outbound WebSocket over TLS (wss) is charged. */
  public static final long OUTBOUND_WEBSOCKET_TLS_BYTES = 140 * 1024;

  /** The word for a TCP connection a node makes out ({@code host.network().connect}). */
  public static final String TCP = "tcp-out";

  /**
   * What an open TCP connection is charged: measured at 17 KiB (its 16 KiB read buffer and the
   * socket), with room for a frame being read.
   */
  public static final long TCP_BYTES = 24 * 1024;

  /**
   * What an open TCP connection with TLS is charged: measured at 61 KiB once records of full size
   * have passed (the TLS buffers grow to them), 28 KiB before.
   */
  public static final long TCP_TLS_BYTES = 72 * 1024;

  public ConnectionNeed {
    if (key == null || key.isBlank()) throw new IllegalArgumentException("A key is required");
    if (what == null || what.isBlank()) throw new IllegalArgumentException("A word is required");
    if (bytes < 0 || platformThreads < 0)
      throw new IllegalArgumentException("Bytes and threads are 0 or more");
  }

  /**
   * An outbound WebSocket a node of this config connects (WebSocket In in connect mode): declared
   * so the deploy counts it, one per node; the engine opens and charges it itself, at these bytes.
   */
  public static ConnectionNeed outboundWebSocket(boolean tls) {
    return new ConnectionNeed(
        "node",
        OUTBOUND_WEBSOCKET,
        tls ? OUTBOUND_WEBSOCKET_TLS_BYTES : OUTBOUND_WEBSOCKET_BYTES,
        0);
  }

  /**
   * A TCP connection a node of this config opens with {@code host.network().connect(host, port,
   * options)}: declared once per host, port and TLS, for the deploy's estimate. Each connection
   * opened is its own socket and is charged on its own while open.
   */
  public static ConnectionNeed tcp(String host, int port, boolean tls) {
    String k = host.toLowerCase(java.util.Locale.ROOT) + ":" + port + (tls ? ":tls" : "");
    return new ConnectionNeed(
        "tcp:" + Integer.toHexString(k.hashCode()) + ":" + k.length(),
        TCP,
        tls ? TCP_TLS_BYTES : TCP_BYTES,
        0);
  }
}
