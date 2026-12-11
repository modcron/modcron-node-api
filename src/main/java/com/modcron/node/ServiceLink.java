// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The link of a service type ({@link ServiceType#link}): what a service runs to hold a connection
 * out of the server for the nodes that name it, as an {@link ServiceEndpoint} holds a path for
 * them. One instance per running service, created with a public no-argument constructor. Since Node
 * API 0.10.
 *
 * <p>The engine runs it while at least one deployed node names the service (its members, {@link
 * LinkHost#members}), and stops it when the last one goes, when the service's settings change (a
 * new instance then starts) and when the server stops. What arrives on its connection goes to a
 * member trigger with {@link Member#serve}; a processing member reaches the running instance with
 * {@link NodeHost#serviceInstance}.
 *
 * @param <S> the service type's settings record
 */
public interface ServiceLink<S extends Record> {

  /**
   * Called once, on a thread of its own; may take time (connect here, or start connecting and
   * return). Throwing fails the link: the service shows the words, and the engine starts a new
   * instance after the trigger back-off.
   */
  default void start(LinkHost<S> host) throws Exception {}

  /**
   * Called once when the instance stops, on a thread of its own: close what it holds. The engine
   * closes the connections it opened through {@link LinkHost#webSocket} after this returns, and
   * releases its memory.
   */
  default void stop() {}

  /**
   * What this instance says of itself now, for the services' status (since Node API 0.10): its
   * state word, since when, and counts of its own. Read when the status is built, at most once a
   * second, on a thread of the engine's: answer at once from what it holds (no I/O, no waiting);
   * one that takes longer than 100 ms or throws is shown as its last answer. Null (the default)
   * says nothing.
   */
  default ServiceState state() {
    return null;
  }
}
