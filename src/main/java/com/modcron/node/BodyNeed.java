// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * What one request body needs of the server's working memory once read, by its content type and
 * declared length: for {@link HttpSource#listen(String, String, HttpHandler, BodyNeed)}. Asked
 * before the body is read, on the request's thread, so it must be cheap (arithmetic, no I/O). The
 * listener uses it to turn away, before reading it, a body whose memory could not be given yet,
 * with 503 and {@code Retry-After}, so a large body that cannot be served does not hold the
 * listener's room for bodies in flight while it waits; one such body at a time on the listener is
 * let through to wait its turn. The server decides what counts as large (a quarter of a MiB at
 * present); smaller bodies are not turned away this way.
 *
 * @since 0.11
 */
@FunctionalInterface
public interface BodyNeed {
  /**
   * @param contentType the request's content type, or null
   * @param length the body's declared length in bytes ({@code Content-Length}); a body without one
   *     (chunked) is not asked about
   * @return the bytes of working memory the handler will reserve for it, 0 for none
   */
  long bytes(String contentType, long length);
}
