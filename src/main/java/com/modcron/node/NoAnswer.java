// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Thrown out of {@link NodeHost#await} when the limit passes before the answer came ("No answer
 * within 30 s"): a {@link NodeError}, so the message leaves by the error output in those words
 * unless the node catches it and does something else. Since Node API 0.10.
 */
public class NoAnswer extends NodeError {
  private static final long serialVersionUID = 1L;

  public NoAnswer(String what) {
    super(what);
  }
}
