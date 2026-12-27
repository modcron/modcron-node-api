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

  /**
   * Bytes given back. Does not block and runs no node code on the calling thread; may be called
   * while the node holds its own locks.
   */
  void give(long bytes);

  /**
   * The most bytes {@link #take} could ever give this connection, with nothing else open; -1 when
   * not known. More than this never fits; up to this, false from {@code take} means not now. It can
   * change with a deploy: ask when it is needed, do not keep it.
   *
   * @since 0.23
   */
  default long capacity() {
    return -1;
  }

  /**
   * Gives back everything it holds, and the connection's place. Does not block and runs no node
   * code on the calling thread; may be called while the node holds its own locks.
   */
  @Override
  void close();
}
