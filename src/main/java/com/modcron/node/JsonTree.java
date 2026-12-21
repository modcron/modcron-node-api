// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * What {@link MemoryEstimate#jsonTree(CharSequence)} counts with: a streaming read of the JSON
 * text that keeps nothing but a few counters, so what it allocates does not grow with the text
 * (the field names kept apart to count each once are the one exception, and are capped).
 *
 * <p>Sizes are as a class histogram gives them (JDK 27, compressed pointers).
 */
final class JsonTree {
  private JsonTree() {}

  /**
   * The deepest nesting read, as Jackson's default mapper reads it (500 in Jackson 3.3): deeper,
   * no figure, as that mapper refuses the text. Not the engine's own limit on a message (200): a
   * node may build a deeper tree before the engine refuses to send it, and it must be counted.
   */
  static final int MAX_NESTING_DEPTH = StreamReadConstraints.DEFAULT_MAX_DEPTH;

  /** The lists and objects of a value in the node's own copy and each copy the engine makes. */
  static final int COPIES = 3;

  /** Field names kept apart to count each once; beyond this many, every name is counted. */
  static final int DISTINCT_NAMES = 10_000;

  /** The characters of the names kept apart, at most. */
  static final int NAME_CHARS = 64 * 1024;

  /** {@link #typical}'s bytes a character: a list of small records counts 37 to 38.3. */
  static final long TYPICAL_PER_CHAR = 39;

  private static final JsonMapper MAPPER =
      JsonMapper.builder(
              JsonFactory.builder()
                  .streamReadConstraints(
                      StreamReadConstraints.builder().maxNestingDepth(MAX_NESTING_DEPTH).build())
                  .build())
          .build();

  static long typical(long chars) {
    return TYPICAL_PER_CHAR * chars + 64;
  }

  static java.util.OptionalLong estimate(CharSequence json) {
    Objects.requireNonNull(json, "json");
    // one leading byte order mark is not counted as JSON: without this, the parse stopped on it
    // and the figure was 64 for any text (a door that reserved this figure and then parsed bytes,
    // whose mark Jackson skips, held 64 bytes for a 15 MB tree)
    CharSequence text = json.length() > 0 && json.charAt(0) == BOM ? new After(json, 1) : json;
    return count(new CharSequenceReader(text), new InMemory(text));
  }

  /** The byte order mark, as a decoder gives it. */
  private static final char BOM = '\uFEFF';

  static java.util.OptionalLong estimate(byte[] json, Charset charset) {
    Objects.requireNonNull(json, "json");
    Objects.requireNonNull(charset, "charset");
    // two decodings of the same bytes, a piece at a time: one for the parser, one for the scan
    // of the texts' characters, which only ever moves forward
    // each skips one leading byte order mark, as Jackson's own reading of bytes does, so the two
    // keep the same places
    return count(
        new AfterMark(new InputStreamReader(new ByteArrayInputStream(json), charset)),
        new Forward(new AfterMark(new InputStreamReader(new ByteArrayInputStream(json), charset))));
  }

  /** A text from a place on, with nothing copied. */
  private record After(CharSequence whole, int from) implements CharSequence {
    @Override
    public int length() {
      return whole.length() - from;
    }

    @Override
    public char charAt(int i) {
      return whole.charAt(from + i);
    }

    @Override
    public CharSequence subSequence(int start, int end) {
      return whole.subSequence(from + start, from + end);
    }
  }

  /** A reader that leaves out one byte order mark at the start. */
  private static final class AfterMark extends Reader {
    private final Reader in;
    private boolean started;

    AfterMark(Reader in) {
      this.in = in;
    }

    @Override
    public int read(char[] into, int off, int len) throws IOException {
      if (len == 0) return 0;
      if (!started) {
        started = true;
        int first = in.read();
        if (first < 0) return -1;
        if (first != BOM) {
          into[off] = (char) first;
          if (len == 1) return 1;
          int n = in.read(into, off + 1, len - 1);
          return n < 0 ? 1 : n + 1;
        }
      }
      return in.read(into, off, len);
    }

    @Override
    public void close() throws IOException {
      in.close();
    }
  }

  /** Where the characters of the texts are read from, from a place on, never back. */
  private interface Source {
    /**
     * What the text between a value's opening quote ({@code from}) and the next token ({@code to},
     * or {@link Long#MAX_VALUE} for the end) takes: at most the characters there, two bytes each
     * if any is past Latin-1.
     */
    long textBytes(long from, long to);
  }

  /** The text is there to read, whole. */
  private record InMemory(CharSequence source) implements Source {
    @Override
    public long textBytes(long from, long to) {
      int a = (int) Math.max(0, from + 1);
      int b = (int) Math.min(source.length(), Math.max(a, to));
      boolean wide = false;
      for (int i = a; i < b && !wide; i++) wide = source.charAt(i) > 0xFF;
      return wide ? 2L * (b - a) : (b - a);
    }
  }

  /** A decoding read a piece at a time, kept forward only: what was read is gone. */
  private static final class Forward implements Source {
    private final Reader in;
    private final char[] piece = new char[4096];
    private int at;
    private int limit;
    private long position; // the characters before piece[at]
    private boolean ended;

    Forward(Reader in) {
      this.in = in;
    }

    private boolean fill() {
      while (at >= limit) {
        if (ended) return false;
        try {
          int n = in.read(piece, 0, piece.length);
          if (n < 0) ended = true;
          at = 0;
          limit = Math.max(n, 0);
        } catch (IOException e) {
          ended = true; // the parser fails on the same bytes in its own way
        }
      }
      return true;
    }

    @Override
    public long textBytes(long from, long to) {
      long a = Math.max(position, from + 1);
      long b = Math.max(a, to);
      while (position < a && fill()) {
        int skip = (int) Math.min(a - position, limit - at);
        at += skip;
        position += skip;
      }
      long chars = 0;
      boolean wide = false;
      while (position < b && fill()) {
        int n = (int) Math.min(b - position, limit - at);
        for (int i = at; i < at + n && !wide; i++) wide = piece[i] > 0xFF;
        at += n;
        position += n;
        chars += n;
      }
      return wide ? 2 * chars : chars;
    }
  }

  /** A read of the characters, with nothing copied. */
  private static final class CharSequenceReader extends Reader {
    private final CharSequence source;
    private int next;

    CharSequenceReader(CharSequence source) {
      this.source = source;
    }

    @Override
    public int read(char[] into, int off, int len) {
      int n = Math.min(len, source.length() - next);
      if (n <= 0) return len == 0 ? 0 : -1;
      for (int i = 0; i < n; i++) into[off + i] = source.charAt(next + i);
      next += n;
      return n;
    }

    @Override
    public void close() {}
  }

  private static java.util.OptionalLong count(Reader reader, Source source) {
    Containers c = new Containers();
    long values = 64;
    Set<String> names = new HashSet<>();
    long nameChars = 0;
    long stringAt = -1; // a text value's opening quote, its end not yet known
    int depth = 0;
    boolean whole = false; // one value read to its end: anything after it is refused
    try (JsonParser p = MAPPER.createParser(reader)) {
      for (JsonToken t; (t = p.nextToken()) != null; ) {
        // a second value, or anything after the first: a JSON mapper refuses the text
        // (FAIL_ON_TRAILING_TOKENS, on by default), so no tree is built and there is no figure
        if (whole) return java.util.OptionalLong.empty();
        if (t.isStructStart()) depth++;
        else if (t.isStructEnd()) depth--;
        if (depth == 0 && t != JsonToken.PROPERTY_NAME) whole = true;
        if (stringAt >= 0) {
          values += text(source.textBytes(stringAt, p.currentTokenLocation().getCharOffset()));
          stringAt = -1;
        }
        switch (t) {
          case START_OBJECT -> c.open(true);
          case START_ARRAY -> c.open(false);
          case END_OBJECT, END_ARRAY -> c.close();
          case PROPERTY_NAME -> {
            String n = p.currentName();
            // names are held once each by the parser's table of names: counted once while few
            // and short (so the set kept to tell them apart stays small); past that, every time
            boolean room = names.size() < DISTINCT_NAMES && nameChars + n.length() <= NAME_CHARS;
            boolean first = room ? names.add(n) : !names.contains(n);
            if (first) {
              values += text(wide(n) ? 2L * n.length() : n.length());
              if (room) nameChars += n.length();
            }
          }
          case VALUE_STRING -> {
            // counted from the source between its quote and the next token, never read into a
            // string here: the parser skips a text not asked for, so a long one is not copied
            // (its escapes count as written, at least what they become)
            c.item();
            values += 16;
            stringAt = p.currentTokenLocation().getCharOffset();
          }
          case VALUE_NUMBER_INT -> {
            c.item();
            values +=
                switch (p.getNumberType()) {
                  case INT -> 16;
                  case LONG -> 24;
                  default -> 16 + 40 + 16 + p.getString().length() / 2; // BigInteger and its ints
                };
          }
          case VALUE_NUMBER_FLOAT -> {
            c.item();
            values += 24; // a double (the mapper reads no BigDecimal)
          }
          default -> c.item(); // true, false, null: one shared node each
        }
      }
      if (stringAt >= 0) {
        values += text(source.textBytes(stringAt, Long.MAX_VALUE));
      }
    } catch (RuntimeException notJson) {
      // not read whole as JSON: no figure (a small one would tell a more lenient parser that a
      // tree of megabytes costs bytes; the caller decides, MemoryEstimate.jsonTree says how)
      return java.util.OptionalLong.empty();
    }
    return java.util.OptionalLong.of(COPIES * c.bytes + values);
  }

  private static boolean wide(String s) {
    for (int i = 0, n = s.length(); i < n; i++) if (s.charAt(i) > 0xFF) return true;
    return false;
  }

  /** A text node's string: the node, the string and its bytes, rounded up to eight. */
  private static long text(long bytes) {
    return 24 + 16 + (bytes + 7) / 8 * 8;
  }

  /**
   * The lists and objects of one copy of a value: an object node with its map (16 + 56), the map's
   * table once it has an entry (16 and 4 a place, from 16 places, doubled past three quarters
   * full), an entry a field (32), and 16 for the view a node's deepCopy makes; a list node with
   * its list (16 + 24) and the list's array once it has an item (16 and 4 a place, from 10 places,
   * half as large again when full).
   */
  private static final class Containers {
    long bytes;
    private long[] counts = new long[16];
    private boolean[] objects = new boolean[16];
    private int depth;

    void open(boolean object) {
      item();
      bytes += object ? 16 + 56 + 16 : 16 + 24;
      if (depth == counts.length) {
        counts = Arrays.copyOf(counts, depth * 2);
        objects = Arrays.copyOf(objects, depth * 2);
      }
      counts[depth] = 0;
      objects[depth++] = object;
    }

    void item() {
      if (depth > 0) counts[depth - 1]++;
    }

    void close() {
      long n = counts[--depth];
      if (n == 0) return;
      if (objects[depth]) {
        long table = 16;
        while (n > table * 3 / 4) table *= 2;
        bytes += 16 + 4 * table + 32 * n;
      } else {
        long places = 10;
        while (places < n) places += places >> 1;
        bytes += (16 + 4 * places + 7) / 8 * 8;
      }
    }
  }
}
