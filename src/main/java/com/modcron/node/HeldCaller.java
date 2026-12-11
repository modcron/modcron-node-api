// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A caller a trigger holds, owed one answer (an HTTP request waiting for its response): handed to
 * the engine with {@link TriggerHost#emitHeld}. The engine calls exactly one of these methods,
 * once, and the trigger writes the answer. Each must return quickly and never wait on the caller
 * (hand the answer to the connection; a slow reader is the connection's matter, not the flow's).
 * Since Node API 0.6.
 *
 * <p>The answer is a whole message ({@link #answer(Message)}), or, for a trigger whose node type
 * declares {@link NodeType#streamReply}, a stream ({@link #answer(Message, StreamIn)}).
 */
public interface HeldCaller {
  /** The stream input of a trigger's stream reply connector. Since Node API 0.7. */
  String STREAM_REPLY = "reply";

  /**
   * A message reached the trigger's reply connector and descends from this caller's request: answer
   * it with that message, as the trigger's node type defines (HTTP In: status, headers and body
   * from the payload).
   *
   * @throws NodeError if the message cannot be made into an answer (said in words; the caller is
   *     then answered as by {@link #gone} and the message leaves by the trigger's error output)
   */
  Answered answer(Message reply) throws NodeError;

  /**
   * A stream reached the trigger's stream reply connector and its origin descends from this
   * caller's request: answer the caller with it, as the trigger's node type defines (HTTP In:
   * status and headers from {@code origin}, then the body as it comes). Since Node API 0.7.
   *
   * <p><b>Unlike {@link #answer(Message)}, this blocks</b>: the engine calls it on the stream's own
   * thread, and it writes the body to the caller as it reads it, at the caller's pace (which is the
   * stream's pace, back to its source), returning when the body has ended. Write the status and
   * headers only with the first byte (or at the end, for an empty body), so that until then the
   * caller can still be answered otherwise:
   *
   * <ul>
   *   <li>a read throwing {@link StreamTimedOut}: no byte came within the caller's wait time
   *       (HTTP In: 504 in words);
   *   <li>a read throwing {@link StreamFailed} before the first byte: the stream failed upstream
   *       (HTTP In: 502 in words);
   *   <li>after the first byte, a failure can only cut the answer short (HTTP In: the connection
   *       is closed without a clean end).
   * </ul>
   *
   * Return what was written; a caller who went away is an exception in words (the stream is then
   * taken down, and its source told). The caller's own deadline no longer applies once this is
   * called: from then on the stream's idle time does.
   *
   * @throws Exception the caller went away, or the answer could not be written
   */
  default Answered answer(Message origin, StreamIn body) throws Exception {
    throw new NodeError("This trigger does not answer with a stream");
  }

  /**
   * No reply reached the trigger before the deadline: answer the caller (HTTP In: 504 in words).
   */
  Answered timedOut();

  /**
   * The exchange cannot finish: the node was removed or its plugin unloaded, or the server is
   * stopping. Answer the caller now (HTTP In: 503 in words).
   *
   * @param why in words, for the answer or the log
   */
  Answered gone(String why);

  /**
   * What an answer was, for the trigger's {@code done} output and its counts.
   *
   * @param status the status the caller got (HTTP status; 0 where the protocol has none)
   * @param bytes the bytes written, or -1 if not counted
   * @param answeredEarlier true when the caller had already been answered by other means (a node
   *     that answers callers): this reply was not written; {@code done} says "answered-earlier"
   */
  record Answered(int status, long bytes, boolean answeredEarlier) {
    public Answered(int status, long bytes) {
      this(status, bytes, false);
    }

    /** The caller had already been answered by other means: nothing was written. */
    public static Answered earlier() {
      return new Answered(0, -1, true);
    }
  }
}
