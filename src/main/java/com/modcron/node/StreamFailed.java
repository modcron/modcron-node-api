// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.IOException;

/**
 * Thrown by a stream's reads and writes once the stream has been taken down: a node on its pipe
 * failed, it was idle too long, or the flow was deployed, disabled or stopped. An {@code
 * IOException}, so copying loops and libraries stop by themselves; a handler need not catch it.
 * Since Node API 0.6.
 */
public class StreamFailed extends IOException {
  private static final long serialVersionUID = 1L;

  public StreamFailed(String why) {
    super(why);
  }
}
