// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A long-lived connection refused because the server's connections would hold more than their share
 * of its memory, or more platform threads than they may: an outbound connection, an MQTT
 * client, a live stream. Nothing was opened. The words name the setting ({@code
 * modcron.connections.memory} or {@code modcron.connections.threads}). A node that gets it waits
 * and tries again, as for any refusal by the server; it is never a crash.
 *
 * @since 0.3
 */
public final class ConnectionsFull extends RuntimeException {
  private static final long serialVersionUID = 1L;

  public ConnectionsFull(String message) {
    super(message, null, false, false);
  }
}
