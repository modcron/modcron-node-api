// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** Performs actions on other nodes in the same namespace. */
public interface NodeControl {
  /**
   * Performs an engine action (pause, resume, disable, enable, reset, release, clear-inbox) or a
   * control action the target's node type declares.
   */
  void perform(String targetNodeId, String action) throws NodeError;
}
