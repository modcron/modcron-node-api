// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import java.util.Objects;

/**
 * How a TCP connection is made and read. Every wait has a limit: a device that goes silent ends a
 * read in words, never holds the node.
 *
 * @param tls whether to speak TLS, checking the server's certificate against the JVM's trusted
 *     authorities and its name against the host
 * @param connectTimeout how long a connection may take to open
 * @param readTimeout how long {@link TcpConnection#read()} waits for a whole frame
 * @param writeTimeout how long {@link TcpConnection#write(byte[])} may wait for a slow peer
 * @param framing how the stream is cut into frames
 * @param maxFrameBytes the largest frame read; a peer sending more is cut off
 */
public record TcpOptions(
    boolean tls,
    Duration connectTimeout,
    Duration readTimeout,
    Duration writeTimeout,
    Framing framing,
    int maxFrameBytes) {

  /** The most any frame may be: 16 MiB. */
  public static final int MAX_FRAME_BYTES = 16 * 1024 * 1024;

  /** Plain TCP, 10 s to connect, 30 s to read or write, lines, 1 MiB frames. */
  public static final TcpOptions DEFAULTS =
      new TcpOptions(
          false,
          Duration.ofSeconds(10),
          Duration.ofSeconds(30),
          Duration.ofSeconds(30),
          Framing.lines(),
          1024 * 1024);

  public TcpOptions {
    Objects.requireNonNull(framing, "framing");
    positive(connectTimeout, "connectTimeout");
    positive(readTimeout, "readTimeout");
    positive(writeTimeout, "writeTimeout");
    if (maxFrameBytes < 1 || maxFrameBytes > MAX_FRAME_BYTES)
      throw new IllegalArgumentException(
          "maxFrameBytes must be 1 to " + MAX_FRAME_BYTES + ", not " + maxFrameBytes);
    if (framing instanceof Framing.Fixed f && f.bytes() > maxFrameBytes)
      throw new IllegalArgumentException("A fixed frame cannot be larger than maxFrameBytes");
  }

  private static void positive(Duration d, String name) {
    if (d == null || d.isNegative() || d.isZero())
      throw new IllegalArgumentException(name + " must be above zero");
  }

  public TcpOptions withTls(boolean tls) {
    return new TcpOptions(tls, connectTimeout, readTimeout, writeTimeout, framing, maxFrameBytes);
  }

  public TcpOptions withFraming(Framing framing) {
    return new TcpOptions(tls, connectTimeout, readTimeout, writeTimeout, framing, maxFrameBytes);
  }

  public TcpOptions withTimeouts(Duration connect, Duration read, Duration write) {
    return new TcpOptions(tls, connect, read, write, framing, maxFrameBytes);
  }

  public TcpOptions withMaxFrameBytes(int maxFrameBytes) {
    return new TcpOptions(tls, connectTimeout, readTimeout, writeTimeout, framing, maxFrameBytes);
  }
}
