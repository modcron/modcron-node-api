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

  /**
   * As {@link #listen(String, String, HttpHandler, BodyNeed)}, asking {@code head} about each
   * request before its body is read ({@link HeadCheck}): a refused request is answered with the
   * verdict's answer and its body is never taken in; one let in reaches the handler carrying the
   * verdict's value ({@link HttpRequest#letInWith}). Since Node API 0.19.
   *
   * <p>A host that cannot ask before reading asks after it, just before the handler, with the same
   * outcome for the sender: only the body has been read (and the request is copied once more to
   * carry the value).
   */
  default Registration listen(
      String method, String path, HttpHandler handler, BodyNeed need, HeadCheck head) {
    java.util.Objects.requireNonNull(handler, "handler");
    if (head == null) return listen(method, path, handler, need);
    return listen(
        method,
        path,
        (request, reply) -> {
          HttpRequest in = HeadChecks.admit(head, request, reply);
          if (in != null) handler.handle(in, reply);
        },
        need);
  }

  /**
   * As {@link #listenStreamingBody(String, String, StreamingHttpHandler)}, asking {@code head}
   * about each request before its body is read ({@link HeadCheck}). A refused request is answered
   * with the verdict's answer while its body is read off and dropped. Since Node API 0.19.
   */
  default Registration listenStreamingBody(
      String method, String path, StreamingHttpHandler handler, HeadCheck head) {
    java.util.Objects.requireNonNull(handler, "handler");
    if (head == null) return listenStreamingBody(method, path, handler);
    return listenStreamingBody(
        method,
        path,
        (request, body, reply) -> {
          HttpRequest in = HeadChecks.admit(head, request, reply);
          if (in != null) handler.handle(in, body, reply);
        });
  }
}
