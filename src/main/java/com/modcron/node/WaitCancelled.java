// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Thrown out of {@link NodeHost#awaitNext} and {@link NodeHost#sleep} when the engine ends the
 * wait: the node is being reset, changed or removed by a deploy, or stopped. The engine has already
 * taken back the messages the handler was processing. It is an {@link Error} so that {@code catch
 * (Exception e)} does not catch it: let it propagate. A handler that swallows it gains nothing; the
 * engine ignores whatever it returns afterwards.
 */
public final class WaitCancelled extends Error {
  public WaitCancelled(String why) {
    super(why, null, false, false);
  }
}
