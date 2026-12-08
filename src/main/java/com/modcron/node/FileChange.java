// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;

/**
 * A change a file watch reports.
 *
 * @param file the file, in its area
 * @param kind what happened to it
 * @param at when the watch saw it settled (a new or changed file) or gone
 */
public record FileChange(FileRef file, Kind kind, Instant at) {
  public enum Kind {
    /** A new file, reported once its size has stopped changing for the settle time. */
    CREATED,
    /**
     * A file changed, reported once its size and time have stopped changing for the settle time.
     */
    CHANGED,
    /** A file gone. */
    DELETED
  }
}
