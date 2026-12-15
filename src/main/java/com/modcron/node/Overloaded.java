// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Thrown by {@link TriggerHost#emit} when the message cannot be taken in now: an inbox it would go
 * to is closed because the server holds as many message bytes as its memory allows. Nothing was
 * emitted. A trigger that answers a caller says so (HTTP In answers 503), and the caller may try
 * again later. A kind of {@link TriggerDisabled}, so a trigger written before it handles it the
 * same way.
 *
 * <p>A refusal of working memory ({@link NodeMemory#reserve}, {@link MemoryLease#grow}) says what
 * happened and what to do about it. Since Node API 0.17 the two come apart: {@link #fact()} and
 * {@link #advice()}, so a node that passes the words on (an error to a caller, a tool result for
 * a model) can leave the advice out when it is not the reader's to follow, without cutting the
 * message by its text. {@link #getMessage()} is the fact, then the advice.
 */
public class Overloaded extends TriggerDisabled {
  private static final long serialVersionUID = 1L;

  private final String fact;
  private final String advice;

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
    super(message);
    this.fact = fact == null ? message : fact;
    this.advice = advice == null ? "" : advice;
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
}
