// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The access a key needs to perform a {@link ControlAction} (since Node API 0.11): one of the
 * server's levels that act on nodes, or (since 0.13) the server's rule for changing credentials; no
 * permission of its own.
 */
public enum ActionLevel {
  /** Any key that may operate the node's namespace: the default, as for every node action. */
  OPERATE,

  /**
   * Only a key that may configure the node's namespace: for an action whose answer is a secret (a
   * pairing code) or that changes what the flow is.
   */
  CONFIGURE,

  /**
   * What changing a credential at the server needs (since Node API 0.13): for an action whose work
   * is the upkeep of the node's or its service's own credentials and of the keys it trusts, such as
   * generating, replacing or forgetting its key, or forgetting or replacing a host key it pinned,
   * wherever it keeps them. A key that may configure the node's namespace; while the server is locked
   * down, a whole-server key; while it is strictly locked down, none. Unlike {@link #CONFIGURE},
   * which a locked-down server refuses to every key, such an action stays open there to the keys
   * that may still change credentials, as the server's own secrets page is. Locked-down modes limit
   * what callers of the Server API may change; a deployed flow's own work, including a Control
   * node's actions, runs as deployed. A server of an older Node API does not load a plugin
   * declaring it.
   */
  CREDENTIAL_UPKEEP
}
