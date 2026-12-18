// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A path's say on a request from its head alone, before its body is read (since Node API 0.19):
 * for {@link HttpSource#listen(String, String, HttpHandler, BodyNeed, HeadCheck)} and {@link
 * HttpSource#listenStreamingBody(String, String, StreamingHttpHandler, HeadCheck)}. A node that
 * lets in only callers with a key checks the key here, so a caller without one is answered before
 * a byte of its body is taken in.
 *
 * <p>Asked on the request's thread, once per request: it must be quick (a lookup, no waiting for
 * anything outside). Nothing bounds it: a check that blocks holds the request's thread, as a
 * handler that blocks does. Its {@link HeadVerdict} lets the request in, with a value carried
 * to the handler ({@link HttpRequest#letInWith}), or refuses it with an answer, which is sent as it
 * is while the body is read off and dropped, never kept.
 *
 * <p>A check that returns null or throws (an exception or a linkage error) lets nothing in: the sender is answered 503 with {@code
 * Retry-After}, as for a trigger that is not accepting.
 *
 * @since 0.19
 */
@FunctionalInterface
public interface HeadCheck {
  /**
   * @param head the request without its body ({@link HttpRequest#bodyLength()} is 0; the declared
   *     length is in its {@code content-length} header, when sent)
   * @return what to do with the request, never null
   */
  HeadVerdict check(HttpRequest head);
}
