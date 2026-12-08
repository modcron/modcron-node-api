// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.OutputStream;

/**
 * The body of an HTTP answer being written as it comes ({@link PendingReply#open}): status and
 * headers have gone out; each {@link #write} goes towards the caller and {@link #flush} pushes what
 * was written onto the wire now (server-sent events, a proxied answer). A write after the caller
 * left throws an {@code IOException}. {@link #close} ends the answer cleanly; {@link #abort} cuts it
 * short, so the caller sees an incomplete answer, never a clean end. Exactly one of the two must be
 * called. Since Node API 0.7.
 */
public abstract class ReplyBody extends OutputStream {
  /** Cuts the answer short: the caller gets no clean end (for a stream that failed midway). */
  public abstract void abort();
}
