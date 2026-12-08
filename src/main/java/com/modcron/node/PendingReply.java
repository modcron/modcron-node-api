// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The answer still owed to one HTTP request. The first answer wins; later ones are refused. A
 * trigger that waits for the flow attaches it to its message with {@link
 * Message#withReplyHandle(PendingReply)}; a node downstream answers with {@link NodeHost#reply}.
 */
public interface PendingReply {
  /** Answers the request. Returns false if it was already answered or has timed out. */
  boolean send(HttpReply reply);

  /** True while the request still waits for an answer. */
  boolean isOpen();
}
