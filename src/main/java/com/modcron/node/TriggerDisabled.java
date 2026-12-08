// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** Thrown by {@link TriggerHost#emit} when the trigger is disabled: the emit is refused. */
public class TriggerDisabled extends RuntimeException {
  private static final long serialVersionUID = 1L;

  public TriggerDisabled(String message) {
    super(message);
  }
}
