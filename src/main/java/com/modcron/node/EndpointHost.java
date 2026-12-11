// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The handle a {@link ServiceEndpoint} receives: its service's settings and its members. Since Node
 * API 0.8.
 *
 * @param <S> the service type's settings record
 */
public interface EndpointHost<S extends Record> {

  /** The service's settings, secret fields filled in, as {@link NodeHost#service} gives them. */
  S settings();

  /** The service's name. */
  String serviceName();

  /** The service's namespace; null for a server service. */
  String namespaceId();

  /** The current snapshot of the members; cheap, rebuilt on change and never on read. */
  Members members();

  /** The endpoint's log, shown on the service in Monitor. */
  Logger log();

  /**
   * Working memory for what the endpoint builds per request (a parsed body, a serialised result):
   * from the namespace's share, or the server's for a server service.
   */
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
   * A current access token for a service type with {@link OAuth}, as {@link NodeHost#accessToken}.
   *
   * @throws NodeError as {@link NodeHost#accessToken} does
   */
  default String accessToken() throws NodeError {
    throw new NodeError("This service type has no sign-in");
  }

  /**
   * This server's id, as each hop its nodes make carries it ({@link Hop#serverId()}; a bridge's
   * hello names it): made once in its data folder and kept with it, for a peer to know it by (since
   * Node API 0.10). Null on a host from before.
   */
  default String serverId() {
    return null;
  }

  /**
   * This server's name as set now ({@code modcron.server-name}), as each hop made now carries it
   * (since Node API 0.10). Null on a host from before.
   */
  default String serverName() {
    return null;
  }

  /**
   * A message arriving from another server or an app, brought in as it came, as {@link
   * TriggerHost#newMessage(Incoming)} makes it (since Node API 0.10): hand it to a member (its
   * {@code serve} or a call of its own) as its message. Refused in words as there.
   *
   * @throws IllegalStateException on a server before Node API 0.10
   */
  default Message newMessage(Incoming incoming) {
    throw new IllegalStateException("This server cannot bring in a message as it came");
  }
}
