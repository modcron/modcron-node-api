// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** Receives one HTTP request on an engine thread. Must only build a message and emit it. */
@FunctionalInterface
public interface HttpHandler {
  void handle(HttpRequest request, PendingReply reply);
}
