// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A context value refused because context would hold more than its share of the server's memory
 *. Nothing was changed: the value before stays as it was. Deleting keys, or a value no larger
 * than the one it replaces, always works. A node that does not catch it sends the message to its
 * error output, as with any other failure; its words say what to do.
 */
public final class ContextFull extends RuntimeException {
  private static final long serialVersionUID = 1L;

  public ContextFull(String message) {
    super(message, null, false, false);
  }
}
