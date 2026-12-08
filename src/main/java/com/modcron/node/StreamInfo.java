// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * What is known about a stream when it starts, passed along the pipe: the next node sees it in
 * {@link StreamIn#info()} unless a node opens its output with other words. Since Node API 0.6.
 *
 * @param name a file name or similar, or null
 * @param contentType a media type such as {@code text/csv}, or null
 * @param length the bytes the stream will carry, or -1 when not known
 */
public record StreamInfo(String name, String contentType, long length) {
  /** Nothing known. */
  public static final StreamInfo NONE = new StreamInfo(null, null, -1);

  public StreamInfo {
    if (length < -1) throw new IllegalArgumentException("length is -1 (not known) or more");
  }
}
