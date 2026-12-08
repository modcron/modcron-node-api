// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** The engine-provided HTTP listener for triggers. Plugins never open their own ports. */
public interface HttpSource {
  /**
   * Starts listening on a path, relative to the namespace (for example {@code /orders}).
   *
   * @param method an HTTP method such as "POST", or "*" for any
   */
  Registration listen(String method, String path, HttpHandler handler);

  /**
   * As {@link #listen}, handing each request's body on unread to the handler, so a body of any
   * size goes through at the sender's pace (an upload into a stream). Since Node API 0.7.
   */
  default Registration listenStreamingBody(
      String method, String path, StreamingHttpHandler handler) {
    throw new UnsupportedOperationException("This listener reads every body whole");
  }
}
