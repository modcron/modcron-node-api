// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.store;

import com.modcron.node.NodeError;

/**
 * Why a store refused a call, in words a person can act on (since Node API 0.11). Left uncaught, it
 * sends the message to the node's error output with that text.
 */
public final class StoreRefused extends NodeError {
  private static final long serialVersionUID = 1L;

  /** The kind of refusal, for a node that handles one of them itself. */
  public enum Reason {
    /** The store, or the server's share for stores, has no room for the write. */
    FULL,
    /** The key or the value was refused: empty, too long, too large, or not JSON a store keeps. */
    VALUE_REFUSED,
    /** The record no longer has the version the call named, or kept changing during an update. */
    VERSION_CONFLICT,
    /** The store is not there now or cannot be opened: worth trying again later. */
    UNAVAILABLE,
    /**
     * No STORE field of the node names the store, so the node may not use it; the words name the
     * field to add it to. Trying again does not help.
     */
    NOT_NAMED
  }

  private final Reason reason;

  public StoreRefused(Reason reason, String what) {
    super(what);
    this.reason = java.util.Objects.requireNonNull(reason);
  }

  /** The kind of refusal. */
  public Reason reason() {
    return reason;
  }
}
