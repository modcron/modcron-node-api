// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Rough sizes on the heap, for a {@link NodeMemory#reserve} estimate: from measurement, a little
 * over rather than under. Add them up for what a node holds at once.
 */
public final class MemoryEstimate {
  private MemoryEstimate() {}

  /** A byte array of this length. */
  public static long bytes(long n) {
    return n + 16;
  }

  /** A string of this many characters (Latin-1; others take two bytes a character). */
  public static long text(long chars) {
    return 2 * chars + 48;
  }

  /**
   * A JSON value parsed from this many characters of text: structured data (many small objects and
   * fields) takes about six times its text; long strings about twice.
   */
  public static long jsonText(long chars) {
    return 6 * chars + 64;
  }

  /** Rows of text, each about {@code avgRowChars} characters, held as JSON objects. */
  public static long rows(long rows, long avgRowChars) {
    return rows * (jsonText(avgRowChars) + 64);
  }
}
