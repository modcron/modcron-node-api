// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Where a node takes a long-lived connection's place in the server's memory (since 0.3):
 * {@code host.connections()}.
 */
public interface NodeConnections {
  /**
   * Opens a place for a connection this node's type declares in {@code connections(config)} for its
   * config, before connecting; close the lease whenever the connection is not open (a drop, a
   * failed connect, {@code stop()}). Nodes that open needs of the same {@code what} and {@code key}
   * share one place. A need the type does not declare for this config fails the plugin's own tests
   * ({@code NodeHarness}).
   *
   * @throws ConnectionsFull when the server's connections have no room now: never fail the node for
   *     it; raise the alarm (the words name the setting) and try again later
   */
  ConnectionLease open(ConnectionNeed need);
}
