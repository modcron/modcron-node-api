// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Thrown by {@link Triggerable#trigger} when the run it would start overlaps one still under way
 * (for a poller: a poll already running, scheduled or by hand). The caller is told "It is already
 * being triggered" (409 in the Server API); not a crash.
 */
public class AlreadyBeingTriggered extends NodeError {
  private static final long serialVersionUID = 1L;

  public AlreadyBeingTriggered() {
    super("It is already being triggered");
  }

  public AlreadyBeingTriggered(String what) {
    super(what);
  }
}
