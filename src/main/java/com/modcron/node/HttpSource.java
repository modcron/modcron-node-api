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
   * As {@link #listen}, saying what each body will need of the server's working memory once read
   * ({@link BodyNeed}, asked before the body is read): a body whose memory could not be given yet
   * is turned away unread with 503 and {@code Retry-After} when it is large, one such at a time on
   * the listener let through to wait. A host that cannot ask listens as {@link #listen} does. Since
   * Node API 0.11.
   */
  default Registration listen(String method, String path, HttpHandler handler, BodyNeed need) {
    return listen(method, path, handler);
  }

  /**
   * As {@link #listen}, handing each request's body on unread to the handler, so a body of any size
   * goes through at the sender's pace (an upload into a stream). Since Node API 0.7.
   */
  default Registration listenStreamingBody(
      String method, String path, StreamingHttpHandler handler) {
    throw new UnsupportedOperationException("This listener reads every body whole");
  }
}
