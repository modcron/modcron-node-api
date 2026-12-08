// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.InputStream;

/**
 * Handles a request whose body is handed on unread ({@link HttpSource#listenStreamingBody}): the
 * request carries no body ({@link HttpRequest#body} is empty), and {@code body} gives it as it
 * arrives, at the sender's pace. It can be read until the request is answered, so answer after it
 * has been read (or answer by a stream reply). A size limit is the node's to count as it reads.
 * Since Node API 0.7.
 */
@FunctionalInterface
public interface StreamingHttpHandler {
  void handle(HttpRequest request, InputStream body, PendingReply reply);
}
