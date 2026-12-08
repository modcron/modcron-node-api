// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** The engine-provided HTTP listener for triggers. Plugins never open their own ports. */
public interface HttpSource {
  /**
   * Starts listening on a path, relative to the namespace (for example {@code /orders}).
   *
   * <p>A path ending in {@code /*} (since Node API 0.7) is a wildcard: {@code /api/*} receives
   * {@code /api} and every path under it, and each request carries the rest in {@link
   * HttpRequest#pathRest()}. An exact path wins over a wildcard, and a longer prefix over a shorter
   * one. A request whose path has a {@code ..} segment is refused (400), never normalised.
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
