// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Thrown by {@link TriggerHost#emit} when the message cannot be taken in now: an inbox it would go
 * to is closed for want of memory, or that inbox is open and the inboxes together hold as many
 * message bytes as the server's memory allows. Nothing was emitted. A trigger that answers a caller
 * says so (HTTP In answers 503), and the caller may try again later. A kind of {@link
 * TriggerDisabled}, so a trigger written before it handles it the same way. A trigger that says
 * nothing when it catches a {@code TriggerDisabled} (as a disabled trigger does) must catch this one
 * first: else a message refused for want of room is lost without a word.
 *
 * <p>A refusal of working memory ({@link NodeMemory#reserve}, {@link MemoryLease#grow}, {@link
 * Message#payload}) says what happened and what to do about it. Since Node API 0.17 the two come
 * apart: {@link #fact()} and {@link #advice()}, so a node that passes the words on (an error
 * record, a tool result for a model) can leave the advice out when it is not the reader's to
 * follow, without cutting the message by its text. {@link #getMessage()} is the fact, then the
 * advice.
 *
 * <p>Since Node API 0.21 a refusal of working memory also says whether waiting can help: {@link
 * #never()}. A server may refuse an emit this way too: the message alone is more than all its
 * inboxes may hold.
 *
 * <p>The words are for the operator: they may name the server's sizes, settings and nodes. Do not
 * send them to a remote party (an HTTP caller, a WebSocket client, a broker, another server): a
 * node that answers one reads {@link #never()} and answers in its own words: "try again later"
 * when it is false, "too large" when it is true.
 */
public class Overloaded extends TriggerDisabled {
  private static final long serialVersionUID = 1L;

  private final String fact;
  private final String advice;
  private final boolean never;

  /** A refusal that does not say its parts: the whole message is the fact, there is no advice. */
  public Overloaded(String message) {
    this(message, message, "");
  }

  /**
   * A refusal in two parts. {@code message} is what {@link #getMessage()} says: the fact, then the
   * advice. {@code advice} may be empty.
   *
   * @since Node API 0.17
   */
  public Overloaded(String message, String fact, String advice) {
    this(message, fact, advice, false);
  }

  /**
   * A refusal in two parts that says whether waiting can help: {@code never} as {@link #never()}
   * returns it.
   *
   * @since Node API 0.21
   */
  public Overloaded(String message, String fact, String advice, boolean never) {
    super(message);
    this.fact = fact == null ? message : fact;
    this.advice = advice == null ? "" : advice;
    this.never = never;
  }

  /**
   * What happened, without what to do about it. The whole message when the server does not say its
   * parts (a server before Node API 0.17, or a refusal that gives no advice).
   *
   * @since Node API 0.17
   */
  public String fact() {
    return fact;
  }

  /**
   * What to do about it ("Try again when they finish, or give the server more memory (...)."), or
   * the empty string when the refusal gives none or the server does not say its parts.
   *
   * @since Node API 0.17
   */
  public String advice() {
    return advice;
  }

  /**
   * Whether the ask can never be given on this server: more than it can ever give one node, however
   * long the node waits or whatever else finishes. Do not retry it or wait for room; treat it as
   * too large (a smaller ask, a smaller piece of work, or more memory for the server). False means
   * "not now": the room may come, so the node may wait or try again later. Always false from a
   * server before Node API 0.21, and for a refusal that is not of working memory (an emit towards
   * a closed inbox).
   *
   * @since Node API 0.21
   */
  public boolean never() {
    return never;
  }
}
