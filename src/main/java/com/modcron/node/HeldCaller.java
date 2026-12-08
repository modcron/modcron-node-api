// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A caller a trigger holds, owed one answer (an HTTP request waiting for its response): handed to
 * the engine with {@link TriggerHost#emitHeld}. The engine calls exactly one of these methods,
 * once, and the trigger writes the answer. Each must return quickly and never wait on the caller
 * (hand the answer to the connection; a slow reader is the connection's matter, not the flow's).
 * Since Node API 0.6.
 *
 * <p>The answer is a whole message for now; an answer of "headers now, body as a stream" will be a
 * second method beside {@link #answer}, so a trigger that implements only these keeps working.
 */
public interface HeldCaller {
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
   * @param answeredEarlier true when the caller had already been answered by other means (an HTTP Response
   *     node): this reply was not written; {@code done} says "answered-earlier"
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
