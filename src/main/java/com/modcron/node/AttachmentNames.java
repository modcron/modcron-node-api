// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Set;

/**
 * The rule for attachment names, and help to keep it: a name is not empty, has no control characters
 * and is at most {@value #MOST_BYTES} bytes of UTF-8. Every other character is a plain one, {@code
 * /} too: a name is not a path.
 *
 * <p>The engine does not refuse a name. A node that takes one from the flow's author or from a
 * message refuses a bad one in words ({@link #problem}). A node that takes names from the other end
 * cleans them ({@link #clean}) and makes equal ones differ ({@link #freeName}), so that no attachment replaces another unasked, and says
 * in its log what it changed.
 *
 * @since 0.25
 */
public final class AttachmentNames {
  private AttachmentNames() {}

  /** The most bytes of UTF-8 a name has. */
  public static final int MOST_BYTES = 255;

  /** The name of an attachment that has none left. */
  private static final String NAMELESS = "attachment";

  /** The longest last extension, dot included, that is kept when a name is cut. */
  private static final int LONGEST_EXTENSION = 16;

  /**
   * Why an attachment should not have this name, as the end of a sentence ("it is empty"), or null
   * when the name is good.
   */
  public static String problem(String name) {
    if (name == null || name.isEmpty()) return "it is empty";
    if (name.chars().anyMatch(Character::isISOControl))
      return "it has a control character, such as a line break";
    int bytes = bytes(name);
    return bytes > MOST_BYTES
        ? "it is " + bytes + " bytes in UTF-8, more than " + MOST_BYTES
        : null;
  }

  /**
   * A name from the other end made good, never refused: its control characters are removed, one with
   * nothing left is {@code attachment}, and one over {@value #MOST_BYTES} bytes is cut, between two
   * characters, keeping its last extension when that is short. A good name comes back as it is.
   *
   * <p>Two names may be equal once they are cleaned: clean first, then {@link #freeName}.
   */
  public static String clean(String name) {
    if (name == null) return NAMELESS;
    StringBuilder left = new StringBuilder(name.length());
    name.codePoints().filter(c -> !Character.isISOControl(c)).forEach(left::appendCodePoint);
    if (left.isEmpty()) return NAMELESS;
    String printable = left.toString();
    if (bytes(printable) <= MOST_BYTES) return printable;
    int end = extensionStart(printable);
    String extension = printable.substring(end);
    if (bytes(extension) > LONGEST_EXTENSION) return start(printable, MOST_BYTES);
    return start(printable.substring(0, end), MOST_BYTES - bytes(extension)) + extension;
  }

  /**
   * The name, or when it is taken the first free one of {@code image (2).png}, {@code image
   * (3).png}, ...: the number stands before the last extension. A new name is at most {@value
   * #MOST_BYTES} bytes: what is before the number is cut to make room.
   *
   * @param name a good name ({@link #problem} is null), or one from {@link #clean}
   * @param taken the names it may not be, such as {@code message.attachments().keySet()} with those
   *     still to be added; not changed
   */
  public static String freeName(String name, Set<String> taken) {
    String free = name;
    for (int n = 2; taken.contains(free); n++) free = numbered(name, n);
    return free;
  }

  private static String numbered(String name, int number) {
    String mark = " (" + number + ")";
    int end = extensionStart(name);
    if (bytes(name) + mark.length() > MOST_BYTES && bytes(name.substring(end)) > LONGEST_EXTENSION)
      end = name.length(); // no extension worth keeping: it is cut with the rest
    String extension = name.substring(end);
    return start(name.substring(0, end), MOST_BYTES - mark.length() - bytes(extension))
        + mark
        + extension;
  }

  /** Where the last extension starts, or the end; a leading dot starts no extension. */
  private static int extensionStart(String name) {
    int dot = name.lastIndexOf('.');
    return dot > 0 ? dot : name.length();
  }

  /** As much of the text as fits this many bytes, never part of a character. */
  private static String start(String text, int most) {
    int end = 0;
    int size = 0;
    while (end < text.length()) {
      int c = text.codePointAt(end);
      size += bytes(c);
      if (size > most) break;
      end += Character.charCount(c);
    }
    return text.substring(0, end);
  }

  private static int bytes(String text) {
    return text.codePoints().map(AttachmentNames::bytes).sum();
  }

  private static int bytes(int codePoint) {
    return codePoint < 0x80 ? 1 : codePoint < 0x800 ? 2 : codePoint < 0x10000 ? 3 : 4;
  }
}
