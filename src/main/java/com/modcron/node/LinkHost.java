// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The handle a {@link ServiceLink} receives: its service's settings, its members and its outbound
 * connections. Since Node API 0.10.
 *
 * @param <S> the service type's settings record
 */
public interface LinkHost<S extends Record> {

  /** The service's settings, secret fields filled in, as {@link NodeHost#service} gives them. */
  S settings();

  /** The service's name. */
  String serviceName();

  /** The namespace of a namespace service; null for a server service. */
  String namespaceId();

  /**
   * Its members now: the trigger members in {@link Members#all}, the processing members in {@link
   * Members#processing}.
   */
  Members members();

  /** Lines in the server's log, under the service's name. */
  Logger log();

  /** Working memory for what it builds (a frame being put together, a batch), counted. */
  NodeMemory memory();

  /**
   * One short line this instance says about itself now ("paired with Lisbon, 3 waiting"), shown
   * with the service in the services' status and the Services view (since Node API 0.10). Same
   * rules as {@link NodeHost#statusText}: null or blank clears it, at most 120 characters, one
   * line, known secret values blanked, the latest wins; gone when the instance stops; the engine's
   * own words ("starting", "failed: …") are shown in its place while they apply; a Monitor key sees
   * only the engine's.
   */
  default void statusText(String text) {}

  /**
   * Outbound WebSocket connections: {@link WebSocketSource#connect} only (a link listens on no
   * path; a service type that listens has an {@link ServiceEndpoint}). Each open connection takes
   * its place in the server's connections share; when the share is full the connection is refused
   * and closed with code 1006 in words: try again later. The engine closes them when the instance
   * stops.
   */
  WebSocketSource webSocket();

  /**
   * A current access token for a service type with {@link OAuth}, as {@link NodeHost#accessToken}.
   */
  default String accessToken() throws NodeError {
    throw new NodeError("This service type has no sign-in");
  }
}
