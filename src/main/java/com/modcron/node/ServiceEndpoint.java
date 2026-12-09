// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The endpoint of a service type ({@link ServiceType#endpoint}): one instance per running service,
 * owning the path its settings name on a flows listener. The engine starts it when the first
 * deployed node names the service and stops it, releasing the path, when the last one goes or the
 * service is removed; a deploy that changes the service's settings restarts it. Requests reach it
 * under the flows listener's own limits (body size, bytes in flight, 503 while the server stops).
 * It hands a request to one of its members with {@link Member#serve}, after which the request is
 * that member's exactly as if the member had received it. Since Node API 0.8.
 *
 * @param <S> the service type's settings record
 */
public interface ServiceEndpoint<S extends Record> {

  /**
   * Called once, before the first request, on a thread of its own; may take time. Meanwhile its
   * path answers 503 in words with {@code Retry-After} (never waits). Throwing fails the endpoint:
   * its path answers 503 in words, and the engine starts it again later.
   */
  default void start(EndpointHost<S> host) throws Exception {}

  /**
   * One request on the service's path, on the listener's thread. Same rule as a trigger's {@link
   * HttpHandler}: answer it or hand it on, never wait for a flow. Throwing answers 500 "The
   * endpoint failed" and is logged on the service; it never reaches another path, flow or member.
   */
  void handle(HttpRequest request, PendingReply reply) throws Exception;

  /** Called once; no request is handled after it returns. */
  default void stop() {}
}
