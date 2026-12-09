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
   * A JSON value parsed from this many characters of text, as the tree holds it once parsed. One
   * factor for every shape, the worst common one, so that what is reserved is enough: measured after
   * a collection, a tree takes 5 to 10 times its text for records of a few fields, about 6 times
   * for arrays of short strings and 3 times for numbers, but more for small objects and arrays,
   * nested or not: about 16 for {@code {"k":[1,"v",{"x":null}]}}, up to about 24 for {@code
   * {"a":1}} each. 12 covers records with room; a node that parses small containers in bulk
   * reserves more itself. The factors are for compressed object pointers (heaps under 32 GB);
   * without them they are about 1.5 times higher.
   *
   * @since 0.8 (12 times; 6 before, which records outgrew)
   */
  public static long jsonText(long chars) {
    return 12 * chars + 64;
  }

  /** Rows of text, each about {@code avgRowChars} characters, held as JSON objects. */
  public static long rows(long rows, long avgRowChars) {
    return rows * (jsonText(avgRowChars) + 64);
  }
}
