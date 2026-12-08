// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A stream answering a held caller brought no byte within the caller's wait time: thrown by the
 * stream's reads in {@link HeldCaller#answer(Message, StreamIn)}, before anything was written, so
 * the caller can still be told (HTTP In: 504). Since Node API 0.7.
 */
public class StreamTimedOut extends StreamFailed {
  private static final long serialVersionUID = 1L;

  public StreamTimedOut(String why) {
    super(why);
  }
}
