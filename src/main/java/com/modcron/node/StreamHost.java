// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * What a stream handler may use: the node's config, log, alarm, context, variables, secrets,
 * services, files, HTTP client, network and working memory, as a message handler. It has no inbox:
 * waiting for, taking or replying to messages, and control of other nodes, are not offered (they
 * throw {@code UnsupportedOperationException} in words). Since Node API 0.6.
 */
public interface StreamHost<C extends Record> extends NodeHost<C> {
  /**
   * Sends a message on one of the node's message outputs while the stream runs (a node turning a
   * stream into messages, such as one per line). It waits while the flow has no room for more new
   * work, so the stream is read only as fast as the flow takes what is made of it; it is never
   * refused for memory. Build the message from {@link StreamIn#origin()}, such as {@code
   * origin.withPayload(piece)}.
   *
   * @throws StreamFailed once the stream has been taken down while waiting
   */
  void send(String output, Message message) throws StreamFailed;
}
