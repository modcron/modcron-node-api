// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Thrown out of {@link NodeHost#awaitNext}, {@link NodeHost#sleep}, {@link Message#payload} and
 * {@link NodeMemory#reserve(long, java.time.Duration) reserve(..., wait)} when the engine ends the
 * wait: the node is being reset, changed or removed by a deploy, or stopped. Out of {@code
 * awaitNext} and {@code sleep}, the engine has already taken back the messages the handler was
 * processing; out of {@code payload()} and {@code reserve(..., wait)}, the message is not taken
 * back. It is an {@link Error} so that {@code catch (Exception e)} does not catch it: let it
 * propagate. A handler that swallows it gains nothing; the engine ignores whatever it returns
 * afterwards.
 */
public final class WaitCancelled extends Error {
  public WaitCancelled(String why) {
    super(why, null, false, false);
  }
}
