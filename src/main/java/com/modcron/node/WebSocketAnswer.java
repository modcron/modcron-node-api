// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Objects;

/**
 * What an {@link ServiceEndpoint} answers a WebSocket upgrade on its path ({@link
 * ServiceEndpoint#webSocket}): take the connection with a handler, or refuse it with an HTTP reply
 * in words. Since Node API 0.10.
 */
public final class WebSocketAnswer {
  private final WebSocketHandler handler;
  private final HttpReply refusal;

  private WebSocketAnswer(WebSocketHandler handler, HttpReply refusal) {
    this.handler = handler;
    this.refusal = refusal;
  }

  /** Takes the connection: the handler gets its frames, as a WebSocket In's does. */
  public static WebSocketAnswer accept(WebSocketHandler handler) {
    return new WebSocketAnswer(Objects.requireNonNull(handler, "handler"), null);
  }

  /**
   * Refuses the connection with this reply, sent instead of the upgrade (a 401 or 403 for a wrong
   * key, a 404 for an unknown pairing, a 409 for one already connected), in words.
   */
  public static WebSocketAnswer refuse(HttpReply reply) {
    return new WebSocketAnswer(null, Objects.requireNonNull(reply, "reply"));
  }

  /** The handler of a taken connection, or null for a refusal. */
  public WebSocketHandler handler() {
    return handler;
  }

  /** The reply of a refusal, or null for a taken connection. */
  public HttpReply refusal() {
    return refusal;
  }
}
