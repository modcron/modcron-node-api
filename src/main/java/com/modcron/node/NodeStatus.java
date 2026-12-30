// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** What a node is doing right now. */
public enum NodeStatus {
  ENABLED,
  /** Picks up nothing; its inbox accumulates. Processing nodes only. */
  PAUSED,
  /** Accepts nothing; messages sent to it are skipped and counted. */
  DISABLED,
  /** Has crashed recently: the crash count is above zero. */
  SOFT_FAILED,
  /**
   * Three crashes in a row (four for a trigger), or a trigger's own {@link TriggerHost#hardFail}, at
   * once. Stays that way until it is reset, or changed and deployed, or its
   * plugin is updated.
   */
  HARD_FAILED
}
