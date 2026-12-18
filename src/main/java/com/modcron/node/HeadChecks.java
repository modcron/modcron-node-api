// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Map;

/**
 * Asking a {@link HeadCheck} in the one way every host does (since Node API 0.19): a verdict that
 * is null, or a check that throws, lets nothing in.
 */
public final class HeadChecks {
  private HeadChecks() {}

  /** The seconds a sender is told to wait when a check gave no verdict. */
  public static final int RETRY_AFTER_SECONDS = 5;

  /** The answer when a check gave no verdict: nothing is let in unchecked. */
  public static HttpReply notChecked() {
    return new HttpReply(
        503,
        Map.of(
            "Content-Type",
            "text/plain; charset=utf-8",
            "Retry-After",
            Integer.toString(RETRY_AFTER_SECONDS)),
        "Unavailable: the request could not be checked. Try again shortly."
            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }

  /**
   * The verdict of {@code head} on {@code request}, never null: a null verdict or a check that
   * throws (a runtime exception, or a linkage error such as a plugin class missing while the
   * plugin is replaced) is {@link HeadVerdict#refuse} with {@link #notChecked()}.
   */
  public static HeadVerdict verdict(HeadCheck head, HttpRequest request) {
    HeadVerdict v;
    try {
      v = head.check(request.bodyLength() == 0 ? request : request.withBody(new byte[0]));
    } catch (RuntimeException | LinkageError e) {
      return HeadVerdict.refuse(notChecked());
    }
    return v == null ? HeadVerdict.refuse(notChecked()) : v;
  }

  /**
   * Asks {@code head} about {@code request}: let in, the request carrying the verdict's value;
   * refused, the answer is sent on {@code reply} and the result is null.
   */
  public static HttpRequest admit(HeadCheck head, HttpRequest request, PendingReply reply) {
    HeadVerdict v = verdict(head, request);
    if (!v.letsIn()) {
      reply.send(v.refusal());
      return null;
    }
    return request.withCarried(v.carried());
  }
}
