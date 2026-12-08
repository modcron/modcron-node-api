// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;

/**
 * Scripts the server's operator put in named folders on the Modcron host (since Node API 0.6;
 * {@link NodeHost#scripts()}). Only a script in such a folder runs, never a command line, as the
 * server's own user: a script can do whatever that user can.
 *
 * <p>The operator makes each folder read-only for that user, so no flow can change what flows run
 * (a folder or script it can write is refused, unless the operator allows writable folders). A name
 * is resolved inside its folder: a link or {@code ..} leading out is refused. The script gets its
 * arguments as they are (no shell), a clean environment (PATH, LANG, HOME and what the node passes)
 * and its folder as working directory. At its time limit, or when the node stops or the server
 * shuts down, it and its children are stopped. A process it leaves running after it ends is not
 * followed and keeps running as the server's user. The server runs a few at once; more wait, within
 * their time limit, then are refused with {@link Overloaded}. When simulated, no script runs.
 */
public interface Scripts {

  /**
   * Runs a script and waits for it to end.
   *
   * @throws NotWhenSimulating in a test run
   * @throws Overloaded when the server's scripts at once are all running, past the time limit
   * @throws NodeError no such folder for this namespace, no such script, a name leading out of its
   *     folder, a script or folder flows could change, or one that cannot be started (the words say
   *     which)
   */
  ScriptResult run(ScriptRun run) throws NodeError;

  /**
   * The scripts in a folder (names relative to it, sorted), for a field's choices.
   *
   * @throws NodeError no such folder for this namespace
   */
  List<String> list(String folder) throws NodeError;

  /** No script folders: every call says so in words. */
  Scripts NONE =
      new Scripts() {
        @Override
        public ScriptResult run(ScriptRun run) throws NodeError {
          throw new NodeError("This server runs no scripts: it has no script folders.");
        }

        @Override
        public List<String> list(String folder) throws NodeError {
          throw new NodeError("This server runs no scripts: it has no script folders.");
        }
      };
}
