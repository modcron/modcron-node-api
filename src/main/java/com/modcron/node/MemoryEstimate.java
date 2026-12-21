// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.Charset;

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
   * <p>This counts the text, not the value: it knows only how long the text is. For a value parsed
   * from JSON text you hold, {@link #jsonTree(CharSequence)} counts the tree from the text itself.
   *
   * @since 0.8 (12 times; 6 before, which records outgrew)
   */
  public static long jsonText(long chars) {
    return 12 * chars + 64;
  }

  /**
   * What the value parsed from this JSON text takes while it is sent: the tree once, plus the
   * copies the engine makes when the message is emitted. The figure follows the engine's copies;
   * never put the factor in a plugin: reserve what this returns.
   *
   * <p>The text is read once as a stream, with nothing kept beyond a few counters (and the field
   * names, each counted once, up to a cap), so nothing the size of the text is allocated. Lists
   * and objects are counted from their shape, so the same length of text can give very different
   * figures: a list of texts takes about 20 times its text, a list of small records about 37, and
   * a list of empty lists or objects up to about 100. Texts and numbers are counted once, at their
   * width (a text with a character beyond Latin-1 takes two bytes a character).
   *
   * <p>It reads the text as Jackson's {@code JsonMapper} with its default settings reads it, and
   * the figure is for that mapper: a text with anything after its one value (a second value,
   * trailing words) is refused there, so it gives no figure here either. A text this cannot read
   * whole as JSON (not JSON, cut short, leading characters a JSON parser refuses, nested deeper
   * than that mapper allows) gives no figure: the result is empty.
   * If the caller's parser is as strict as this one, empty means that no tree will be built. If it
   * accepts more, the caller must reserve {@link #jsonTreeTypical(long)} for the text's length
   * when the result is empty.
   *
   * @param json the JSON text, read once from start to end
   * @return bytes, for {@link NodeMemory#reserve}; empty when the text is not JSON as this reads it
   * @since 0.22
   */
  public static java.util.OptionalLong jsonTree(CharSequence json) {
    return JsonTree.estimate(json);
  }

  /**
   * {@link #jsonTree(CharSequence)} for JSON text held as bytes in this charset: the same figure as
   * for the decoded text (UTF-8, UTF-16 and Latin-1 give the same for the same characters). The
   * bytes are decoded a piece at a time, never as one string.
   *
   * @param json the encoded JSON text
   * @param charset how it is encoded; one byte order mark at the start is left out, as a JSON
   *     parser reading bytes leaves it out
   * @return bytes; empty when the text is not JSON as this reads it
   * @since 0.22
   */
  public static java.util.OptionalLong jsonTree(byte[] json, Charset charset) {
    return JsonTree.estimate(json, charset);
  }

  /**
   * An estimate, as {@link #jsonTree(CharSequence)} counts, for JSON of this many characters that
   * has not been seen yet and is a list of small records ({@code [{"i":1,"v":"ab"},…]}). It is
   * <b>not an upper bound</b>: lists of texts or numbers take less, but lists of empty lists or
   * empty objects take up to about three times as much. Where the text can be read, use {@link
   * #jsonTree(CharSequence)} instead.
   *
   * @param chars the length of the JSON text in characters
   * @since 0.22
   */
  public static long jsonTreeTypical(long chars) {
    return JsonTree.typical(chars);
  }

  /** Rows of text, each about {@code avgRowChars} characters, held as JSON objects. */
  public static long rows(long rows, long avgRowChars) {
    return rows * (jsonText(avgRowChars) + 64);
  }
}
