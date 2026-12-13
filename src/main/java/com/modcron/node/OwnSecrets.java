// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;
import java.util.Optional;

/**
 * Secrets a node or a service made itself (since Node API 0.5), such as a private key a node
 * generated, kept in the server's encrypted secrets store beside the operator's secrets: never
 * shown, exported or logged (their values are blanked in log lines). From {@link
 * NodeHost#ownSecrets()} (the node's own) or {@link NodeHost#ownSecrets(String)} (a service's,
 * shared by the nodes of its plugin that use it).
 *
 * <p>A space holds at most 16 names, each value at most 16 KiB and all of them at most 64 KiB, and
 * takes at most 30 writes a minute; the server keeps at most 4 MiB of them. Names are 1 to 64
 * characters: lowercase letters, digits, '.', '_' and '-', starting with a letter or digit. A space
 * goes when its node or service does (removed by a deploy, or now of another type); the operator
 * may delete one on the secrets page. A node must therefore always be ready to find a name missing
 * and say what to do, such as "No key yet: generate one".
 *
 * <p>In a control action, a write or delete is the action's caller's to make: refused, in words,
 * when the key that pressed it could not change a credential at the Server API (a key below
 * Configure, a namespace key or any key in locked-down mode as the server says). The right goes
 * with the space obtained in that action: to write from a task or a thread the action starts, hand
 * it this space, not one obtained there afresh. A space kept past the action carries nothing of
 * it, and the node's own work (a token refresh) writes as it always does.
 */
public interface OwnSecrets {

  /** The value kept under this name, if any. */
  Optional<String> get(String name);

  /**
   * Keeps {@code value} under {@code name}, replacing what was there. Returns once it is on disk.
   * Writing the value that is there already writes nothing.
   *
   * @throws NotWhenSimulating while the node is being simulated: a test run changes nothing
   * @throws NodeError past a limit, for a name not of the form, for a server service's space
   *     outside an action called with a whole-server key, or when the store cannot be written (the
   *     words say which)
   */
  void put(String name, String value) throws NodeError;

  /**
   * Forgets the value kept under this name.
   *
   * @return whether there was one
   * @throws NotWhenSimulating while the node is being simulated
   * @throws NodeError as for {@link #put}
   */
  boolean delete(String name) throws NodeError;

  /** The names kept, sorted. */
  List<String> names();
}
