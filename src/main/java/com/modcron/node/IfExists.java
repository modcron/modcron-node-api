// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * What a move or a copy does when its target exists (since Node API 0.8): {@link FileRef#moveTo(
 * FileRef, IfExists)} and {@link FileRef#copyTo(FileRef, IfExists)}.
 */
public enum IfExists {
  /** Refused in words; nothing changes. What the one-argument calls do. */
  FAIL,
  /**
   * The target is replaced in one step: the new file is written beside it and renamed over it, so
   * the old one stays whole until the new one is complete. A folder is never replaced.
   */
  REPLACE
}
