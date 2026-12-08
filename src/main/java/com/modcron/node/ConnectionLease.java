// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A long-lived connection's place in the server's memory, taken with {@link
 * NodeHost#connections}: an MQTT client, or any connection a plugin keeps open. Close it when the
 * connection ends; closing twice does nothing.
 *
 * @since 0.3
 */
public interface ConnectionLease extends AutoCloseable {
  /**
   * More bytes for this connection while it holds them (a message being assembled, a queue).
   *
   * @return false when the server's connections cannot give them: drop or refuse what needed them
   */
  boolean take(long bytes);

  /** Bytes given back. */
  void give(long bytes);

  /** Gives back everything it holds, and the connection's place. */
  @Override
  void close();
}
