// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A {@link Member} used after its node went away or was redeployed: read the members again. Unlike
 * a plain {@link TriggerDisabled}, the member is not switched off: catch this one first. Since Node
 * API 0.8.
 */
public class MemberGone extends TriggerDisabled {
  private static final long serialVersionUID = 1L;

  public MemberGone(String message) {
    super(message);
  }
}
