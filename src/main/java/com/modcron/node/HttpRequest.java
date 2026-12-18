// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * One HTTP request received by the engine-provided listener.
 *
 * @param path the request's path relative to the namespace, decoded
 * @param query query parameters (first value of each)
 * @param headers header names in lower case
 * @param pathRest on a wildcard path ({@code /api/*}): what follows the prefix, with its leading
 *     slash and its percent-encoding as sent ({@code /orders/7} for {@code /api/orders/7}), empty
 *     for the prefix itself; null on an exact path. Since Node API 0.7.
 * @param url the whole URL as the request reached the listener (scheme, host, port, path as sent
 *     and the query; never user info), or null when the listener does not know it. The scheme is
 *     the listener's own and the host is the request's Host header: behind a reverse proxy that is
 *     the proxy's request to the server, as X-Forwarded-* headers are not applied (they are in
 *     {@code headers}). Since Node API 0.7.
 * @param letInWith the value the path's {@link HeadCheck} carried when it let this request in
 *     ({@link HeadVerdict#letIn(tools.jackson.databind.JsonNode)}), or null: no check, or one that
 *     carried nothing. Since Node API 0.19.
 */
public record HttpRequest(
    String method,
    String path,
    Map<String, String> query,
    Map<String, List<String>> headers,
    String contentType,
    byte[] body,
    String pathRest,
    String url,
    tools.jackson.databind.JsonNode letInWith) {

  public HttpRequest {
    query = query == null ? Map.of() : Map.copyOf(query);
    headers = headers == null ? Map.of() : Map.copyOf(headers);
    body = body == null ? new byte[0] : body.clone();
    letInWith = letInWith == null ? null : letInWith.deepCopy();
  }

  /** A request with nothing carried by a head check (as before Node API 0.19). */
  public HttpRequest(
      String method,
      String path,
      Map<String, String> query,
      Map<String, List<String>> headers,
      String contentType,
      byte[] body,
      String pathRest,
      String url) {
    this(method, path, query, headers, contentType, body, pathRest, url, null);
  }

  /** A request on an exact path, with no URL. */
  public HttpRequest(
      String method,
      String path,
      Map<String, String> query,
      Map<String, List<String>> headers,
      String contentType,
      byte[] body) {
    this(method, path, query, headers, contentType, body, null, null, null);
  }

  /** This request with another body (the rest as it is). */
  public HttpRequest withBody(byte[] other) {
    return new HttpRequest(
        method, path, query, headers, contentType, other, pathRest, url, letInWith);
  }

  /** This request carrying {@code value} from its head check (the rest as it is). Since 0.19. */
  public HttpRequest withLetInWith(tools.jackson.databind.JsonNode value) {
    return new HttpRequest(method, path, query, headers, contentType, body, pathRest, url, value);
  }

  /** The value carried by the head check, a copy (null when none). */
  @Override
  public tools.jackson.databind.JsonNode letInWith() {
    return letInWith == null ? null : letInWith.deepCopy();
  }

  /** The body as UTF-8 text. */
  public String bodyText() {
    return new String(body, StandardCharsets.UTF_8);
  }

  /** The first value of a header (name in any case), or null. */
  public String header(String name) {
    List<String> values = headers.get(name.toLowerCase(java.util.Locale.ROOT));
    return values == null || values.isEmpty() ? null : values.getFirst();
  }

  /**
   * The body's length in bytes, without copying it as {@link #body()} does: for a check of its size
   * before reading it. Since Node API 0.8.
   */
  public int bodyLength() {
    return body.length;
  }

  /** A copy of the body. */
  @Override
  public byte[] body() {
    return body.clone();
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof HttpRequest r
        && method.equals(r.method)
        && path.equals(r.path)
        && query.equals(r.query)
        && headers.equals(r.headers)
        && java.util.Objects.equals(contentType, r.contentType)
        && java.util.Arrays.equals(body, r.body)
        && java.util.Objects.equals(pathRest, r.pathRest)
        && java.util.Objects.equals(url, r.url)
        && java.util.Objects.equals(letInWith, r.letInWith);
  }

  @Override
  public int hashCode() {
    return java.util.Objects.hash(
                method, path, query, headers, contentType, pathRest, url, letInWith)
            * 31
        + java.util.Arrays.hashCode(body);
  }
}
