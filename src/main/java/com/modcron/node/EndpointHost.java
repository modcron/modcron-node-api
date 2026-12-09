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
   * A current access token for a service type with {@link OAuth}, as {@link NodeHost#accessToken}.
   *
   * @throws NodeError as {@link NodeHost#accessToken} does
   */
  default String accessToken() throws NodeError {
    throw new NodeError("This service type has no sign-in");
  }
}
