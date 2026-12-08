// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * One HTTP request received by the engine-provided listener.
 *
 * @param path the path relative to the namespace, as registered
 * @param query query parameters (first value of each)
 * @param headers header names in lower case
 */
public record HttpRequest(
    String method,
    String path,
    Map<String, String> query,
    Map<String, List<String>> headers,
    String contentType,
    byte[] body) {

  public HttpRequest {
    query = query == null ? Map.of() : Map.copyOf(query);
    headers = headers == null ? Map.of() : Map.copyOf(headers);
    body = body == null ? new byte[0] : body.clone();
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
        && java.util.Arrays.equals(body, r.body);
  }

  @Override
  public int hashCode() {
    return java.util.Objects.hash(method, path, query, headers, contentType) * 31
        + java.util.Arrays.hashCode(body);
  }
}
