// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import java.util.Arrays;

/**
 * How a TCP byte stream is cut into messages ({@link TcpConnection#read()}). Every framing is
 * bounded by {@link TcpOptions#maxFrameBytes()}: a peer that sends more without a frame ending is
 * cut off, and the read throws in words.
 */
public sealed interface Framing {

  /** Lines ending in {@code \n}; a {@code \r} before it is dropped. The line end is not kept. */
  record Lines() implements Framing {}

  /** Frames ending in these bytes (such as ETX, {@code 0x03}); the delimiter is not kept. */
  record Delimiter(byte[] delimiter) implements Framing {
    public Delimiter {
      if (delimiter == null || delimiter.length == 0)
        throw new IllegalArgumentException("A delimiter has at least one byte");
      delimiter = delimiter.clone();
    }

    @Override
    public byte[] delimiter() {
      return delimiter.clone();
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Delimiter d && Arrays.equals(delimiter, d.delimiter);
    }

    @Override
    public int hashCode() {
      return Arrays.hashCode(delimiter);
    }

    @Override
    public String toString() {
      return "Delimiter" + Arrays.toString(delimiter);
    }
  }

  /** Frames of exactly this many bytes. */
  record Fixed(int bytes) implements Framing {
    public Fixed {
      if (bytes < 1) throw new IllegalArgumentException("A fixed frame has at least one byte");
    }
  }

  /**
   * A length, then that many bytes: the length takes {@code headerBytes} (1, 2 or 4) bytes, big- or
   * little-endian; {@code includesHeader} when the length counts the header too. The frame returned
   * is the body without the header.
   */
  record LengthPrefix(int headerBytes, boolean bigEndian, boolean includesHeader)
      implements Framing {
    public LengthPrefix {
      if (headerBytes != 1 && headerBytes != 2 && headerBytes != 4)
        throw new IllegalArgumentException("A length takes 1, 2 or 4 bytes");
    }
  }

  /**
   * Whatever arrives until the peer is quiet for {@code idle}: one frame per burst. For streams
   * with no framing of their own.
   */
  record WhateverArrives(Duration idle) implements Framing {
    public WhateverArrives {
      if (idle == null || idle.isNegative() || idle.isZero())
        throw new IllegalArgumentException("A quiet time above zero is required");
    }
  }

  static Framing lines() {
    return new Lines();
  }

  static Framing delimiter(byte... delimiter) {
    return new Delimiter(delimiter);
  }

  static Framing fixed(int bytes) {
    return new Fixed(bytes);
  }

  static Framing lengthPrefix(int headerBytes, boolean bigEndian, boolean includesHeader) {
    return new LengthPrefix(headerBytes, bigEndian, includesHeader);
  }

  static Framing whateverArrives(Duration idle) {
    return new WhateverArrives(idle);
  }
}
