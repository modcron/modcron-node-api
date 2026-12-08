// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Simulate changes nothing outside Modcron, and this call would have: a file write, delete or move
 * while the node is being simulated. A node that can say what it would have done instead (File
 * Write shows the file it would write) catches it with {@code instanceof}; never parse the words.
 * Uncaught it is an ordinary {@link NodeError}: the simulated message goes to the error output in
 * its words.
 */
public class NotWhenSimulating extends NodeError {
  private static final long serialVersionUID = 1L;

  /**
   * @param what the words for the person simulating
   */
  public NotWhenSimulating(String what) {
    super(what);
  }
}
