// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** An answer to an HTTP request. */
public record HttpReply(int status, Map<String, String> headers, byte[] body) {

  public HttpReply {
    headers = headers == null ? Map.of() : Map.copyOf(headers);
    body = body == null ? new byte[0] : body.clone();
  }

  public static HttpReply json(int status, JsonNode body) {
    return new HttpReply(
        status,
        Map.of("Content-Type", "application/json"),
        body.toString().getBytes(StandardCharsets.UTF_8));
  }

  public static HttpReply text(int status, String body) {
    return new HttpReply(
        status,
        Map.of("Content-Type", "text/plain; charset=utf-8"),
        body.getBytes(StandardCharsets.UTF_8));
  }

  public static HttpReply status(int status) {
    return new HttpReply(status, Map.of(), new byte[0]);
  }

  /** A copy of the body. */
  @Override
  public byte[] body() {
    return body.clone();
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof HttpReply r
        && status == r.status
        && headers.equals(r.headers)
        && java.util.Arrays.equals(body, r.body);
  }

  @Override
  public int hashCode() {
    return java.util.Objects.hash(status, headers) * 31 + java.util.Arrays.hashCode(body);
  }
}
