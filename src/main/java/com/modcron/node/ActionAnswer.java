// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * What a {@link ControlAction} hands back to whoever pressed it (since Node API 0.11): a method
 * returning this instead of {@code void}, such as a pairing code made on request. The answer goes
 * only into the reply of that one call: never into events, live streams, the node's status, its
 * log, the server's log or the audit trail. A Control node performing the action gets nothing back,
 * and a test run (simulate) does not perform it.
 *
 * <p>A {@link #secret} answer is shown once, to that caller, and is not kept by the server. The
 * node must not keep it readable either: keep only what checks it (a hash), and let it expire.
 */
public final class ActionAnswer {
  /** The most an answer's text holds, in UTF-8 bytes. */
  public static final int MAX_BYTES = 4096;

  private final String text;
  private final boolean secret;

  private ActionAnswer(String text, boolean secret) {
    Objects.requireNonNull(text, "text");
    int bytes = text.getBytes(StandardCharsets.UTF_8).length;
    if (bytes > MAX_BYTES)
      throw new IllegalArgumentException(
          "An action's answer is at most " + MAX_BYTES + " bytes; this one is " + bytes);
    this.text = text;
    this.secret = secret;
  }

  /** A plain answer, such as "3 devices paired". */
  public static ActionAnswer text(String text) {
    return new ActionAnswer(text, false);
  }

  /** A secret answer, such as a one-time pairing code: shown once, kept by no one. */
  public static ActionAnswer secret(String text) {
    return new ActionAnswer(text, true);
  }

  public String text() {
    return text;
  }

  public boolean secret() {
    return secret;
  }

  /** Never the text: an answer printed by mistake says only what it is. */
  @Override
  public String toString() {
    return secret ? "ActionAnswer[secret]" : "ActionAnswer[text, " + text.length() + " chars]";
  }
}
