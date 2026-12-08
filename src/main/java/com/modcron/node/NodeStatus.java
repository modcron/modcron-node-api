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
  /** Three crashes in a row. Stays that way until reset. */
  HARD_FAILED
}
