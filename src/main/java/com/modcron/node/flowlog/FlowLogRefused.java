// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.flowlog;

import com.modcron.node.NodeError;

/**
 * A log did not take an entry (since Node API 0.27), in words a person can act on. Nothing of the
 * entry was written. Uncaught, it sends the message to the node's error output with that text.
 */
public final class FlowLogRefused extends NodeError {
  private static final long serialVersionUID = 1L;

  /** The kind of refusal, for a node that handles one of them itself. */
  public enum Reason {
    /**
     * The entry could not be written now: the server's disk or memory has no room for it, or the
     * disk refused it. Worth trying again later.
     */
    NOT_WRITTEN,
    /** The entry is too large, missing, or not an object where the log takes objects. */
    ENTRY_REFUSED,
    /** The log is not there now or cannot be opened: worth trying again later. */
    UNAVAILABLE,
    /**
     * No FLOW_LOG field of the node names the log, so the node may not write to it; the words name
     * the field to add it to. Trying again does not help.
     */
    NOT_NAMED
  }

  private final Reason reason;

  public FlowLogRefused(Reason reason, String what) {
    super(what);
    this.reason = java.util.Objects.requireNonNull(reason);
  }

  /** The kind of refusal. */
  public Reason reason() {
    return reason;
  }
}
