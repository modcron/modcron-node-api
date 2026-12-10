// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.OutputStream;

/** The stream outputs of a {@link StreamNode} handling one stream. Since Node API 0.6. */
public interface StreamOuts {
  /**
   * Opens one of the node's stream outputs for this stream, once; the engine closes it when the
   * handler returns. Writes wait while the nodes reading are behind. An output connected to
   * nothing gives a stream that drops what is written.
   *
   * @param info what to say about it; null passes on what the stream in said
   * @throws IllegalArgumentException for an output the node type does not declare, or one opened
   *     before
   */
  OutputStream open(String output, StreamInfo info);

  /**
   * As {@link #open(String, StreamInfo)}, the new stream starting from {@code origin}: a message
   * made from the stream's origin during the stream (for example what an upstream answered, at a
   * result path), which the nodes reading it see as their stream's origin. It keeps the stream's
   * trace, so a stream reply still finds its caller. Since Node API 0.7.
   *
   * @param origin a message made from {@link StreamIn#origin()}; null is the same as {@link
   *     #open(String, StreamInfo)}
   * @throws IllegalArgumentException for an origin not made from the stream's own, or as {@link
   *     #open(String, StreamInfo)}
   */
  default OutputStream open(String output, Message origin, StreamInfo info) {
    if (origin == null) return open(output, info);
    throw new UnsupportedOperationException("This engine cannot start a stream from a new origin");
  }

  /**
   * What the node sends once this stream has ended cleanly (a signature over what passed, a
   * verdict, a count): set at most once during {@code onStream}, sent after the node's stream has
   * ended, as a handler's result is (the same admission; a refusal leaves by the error output in
   * words), its messages made from {@link StreamIn#origin()}. Not sent when the stream failed or
   * was stopped. It may not open a stream. Since Node API 0.9.
   *
   * @throws IllegalStateException when set before for this stream
   * @throws IllegalArgumentException for a result that opens a stream
   */
  default void result(Outputs result) {
    throw new UnsupportedOperationException("This engine cannot send a stream node's result");
  }
}
