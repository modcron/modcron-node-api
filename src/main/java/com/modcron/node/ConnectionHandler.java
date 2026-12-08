// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Takes TCP connections the engine accepted for a node that speaks its own protocol on them (an SSH
 * server, say): {@link SocketSource#accept}. Since Node API 0.6.
 */
@FunctionalInterface
public interface ConnectionHandler {
  /**
   * One accepted connection, on a virtual thread of its own: it may block for as long as the
   * connection lasts. When this returns or throws, the engine closes the connection.
   */
  void accepted(AcceptedConnection connection) throws Exception;
}
