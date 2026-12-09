// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The answer still owed to one HTTP request. The first answer wins; later ones are refused. A
 * trigger that waits for the flow attaches it to its message with {@link
 * Message#withReplyHandle(PendingReply)}; a node downstream answers with {@link NodeHost#reply}.
 */
public interface PendingReply {
  /**
   * Answers the request. Returns false if it was already answered or has timed out.
   *
   * <p>A large answer may wait here while answers being written fill the listener's room (since
   * Node API 0.8): the wait is the node's like its other waits (its time limit's clock stopped,
   * ended by its stop, reset or a deploy) and ends as soon as the request no longer waits, which
   * returns false with nothing kept. Hold none of your own locks across this call.
   */
  boolean send(HttpReply reply);

  /** True while the request still waits for an answer. */
  boolean isOpen();

  /**
   * Answers the request with a body written as it comes (a stream reply): the status and headers
   * go out now, and the body through what this returns. The first answer wins, so a later {@link
   * #send} is refused. Hop-by-hop headers ({@code Connection}, {@code Transfer-Encoding}, {@code
   * Content-Length}, …) given here are left out; the length decides the framing. Since Node API
   * 0.7.
   *
   * @param status a final status, 200 to 599
   * @param headers names and their values; a name may repeat ({@code Set-Cookie})
   * @param length the body's bytes when known (sent as {@code Content-Length}; writing more or
   *     fewer cuts the answer short), or -1: sent in chunks
   * @throws java.io.IOException the request was already answered, or has timed out
   */
  default ReplyBody open(int status, java.util.Map<String, java.util.List<String>> headers, long length)
      throws java.io.IOException {
    throw new java.io.IOException("This request cannot be answered as a stream");
  }
}
