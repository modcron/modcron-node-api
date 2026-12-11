// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The access a key needs to perform a {@link ControlAction} (since Node API 0.11): one of the
 * server's two levels that act on nodes, no permission of its own.
 */
public enum ActionLevel {
  /** Any key that may operate the node's namespace: the default, as for every node action. */
  OPERATE,

  /**
   * Only a key that may configure the node's namespace: for an action whose answer is a secret (a
   * pairing code) or that changes what the flow is.
   */
  CONFIGURE
}
