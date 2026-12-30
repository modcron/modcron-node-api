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
   * One short line this instance says about itself now ("paired with Lisbon, 3 waiting"), given
   * with the service in the services' status of the Server API (since Node API 0.10). Same
   * rules as {@link NodeHost#statusText}: null or blank clears it, one line, known
   * secret values blanked, the latest wins; gone when the instance stops; the engine's own words
   * ("starting", "failed: …") are shown in its place while they apply; a Monitor key sees only the
   * engine's. At most 300 characters (120 on a server with a Node API before 0.25); a longer one is
   * cut.
   */
  default void statusText(String text) {}

  /**
   * Says how this link's service is doing as a whole (since Node API 0.13), as {@link
   * NodeHost#serviceStatus(String, ServiceHealth, String)} does for a node, with its rules: only
   * the service's own failures (its peer refuses the key, cannot be reached, its certificate is not
   * trusted), one line of at most 300 characters, never a secret; an event only when the level
   * changes. Not the link's own line: {@link #statusText(String)} stays about the link itself.
   */
  default void serviceStatus(ServiceHealth health, String words) {}

  /**
   * The service's own secrets (since Node API 0.10): the space its nodes read with {@link
   * NodeHost#ownSecrets(String)}, written here by the running instance itself (a far side's key it
   * pinned, a pairing token it spent), for a server service too and outside any action: what a
   * service keeps of its own is its own to write. The usual bounds apply (names, sizes, writes a
   * minute).
   *
   * @throws NodeError if this server keeps no own secrets
   */
  default OwnSecrets ownSecrets() throws NodeError {
    throw new NodeError("This server keeps no secrets for services.");
  }

  /**
   * The plugin's data folder for the service's scope (since Node API 0.10): its namespace's folder,
   * as its nodes get with {@link NodeHost#pluginData()}, or for a server service a folder of its
   * own beside the namespaces'. A namespace service's folder is the one its plugin's nodes in that
   * namespace use: shared with them. Writable by the instance (the ids it has seen, say); not
   * metered.
   *
   * @throws NodeError if this server keeps no plugin data, or the folder cannot be made
   */
  default java.nio.file.Path pluginData() throws NodeError {
    throw new NodeError("This server keeps no plugin data.");
  }

  /** This server's id, as {@link EndpointHost#serverId()} (since Node API 0.10). */
  default String serverId() {
    return null;
  }

  /** This server's name as set now, as {@link EndpointHost#serverName()} (since Node API 0.10). */
  default String serverName() {
    return null;
  }

  /**
   * A message arriving from the far side, brought in as it came, as {@link
   * EndpointHost#newMessage(Incoming)} (since Node API 0.10).
   *
   * @throws IllegalStateException on a server before Node API 0.10
   */
  default Message newMessage(Incoming incoming) {
    throw new IllegalStateException("This server cannot bring in a message as it came");
  }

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
