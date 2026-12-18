// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Objects;
import tools.jackson.databind.JsonNode;

/**
 * What a {@link HeadCheck} says of a request (since Node API 0.19): let it in, maybe with a value
 * carried to the handler, or refuse it with an answer.
 *
 * @since 0.19
 */
public final class HeadVerdict {
  private static final HeadVerdict IN = new HeadVerdict(null, null);

  private final JsonNode carried;
  private final HttpReply refusal;

  private HeadVerdict(JsonNode carried, HttpReply refusal) {
    this.carried = carried;
    this.refusal = refusal;
  }

  /** Let the request in, carrying nothing. */
  public static HeadVerdict letIn() {
    return IN;
  }

  /**
   * Let the request in, carrying {@code value} to the handler as {@link HttpRequest#letInWith}:
   * what the check found (the record of a caller's key), so the handler need not look again.
   */
  public static HeadVerdict letIn(JsonNode value) {
    return value == null ? IN : new HeadVerdict(value.deepCopy(), null);
  }

  /** Refuse the request: {@code answer} is sent and the body is never taken in. */
  public static HeadVerdict refuse(HttpReply answer) {
    return new HeadVerdict(null, Objects.requireNonNull(answer, "answer"));
  }

  /** Whether the request is let in. */
  public boolean lets() {
    return refusal == null;
  }

  /** The value carried to the handler, or null (also for a refusal). */
  public JsonNode carried() {
    return carried == null ? null : carried.deepCopy();
  }

  /** The answer of a refusal, or null when the request is let in. */
  public HttpReply refusal() {
    return refusal;
  }

  @Override
  public String toString() {
    return refusal == null
        ? (carried == null ? "let in" : "let in, carrying a value")
        : "refused with " + refusal.status();
  }
}
