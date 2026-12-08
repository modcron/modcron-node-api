// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * An expected failure. Thrown from a handler, it sends the input message to the error output with
 * an error record. Any other exception is a crash.
 */
public class NodeError extends Exception {
  private static final long serialVersionUID = 1L;

  public NodeError(String what) {
    super(what);
  }

  public NodeError(String what, Throwable cause) {
    super(what, cause);
  }
}
