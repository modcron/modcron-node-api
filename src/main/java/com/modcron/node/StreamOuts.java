// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.OutputStream;

/** The stream outputs of a {@link StreamNode} handling one stream. Since Node API 0.6. */
public interface StreamOuts {
  /**
   * Opens one of the node's stream outputs for this stream, once; the engine closes it when the
   * handler returns. Writes wait while the nodes reading are behind. An output connected to
   * nothing gives a stream that drops what is written.
   *
   * @param info what to say about it; null passes on what the stream in said
   * @throws IllegalArgumentException for an output the node type does not declare, or one opened
   *     before
   */
  OutputStream open(String output, StreamInfo info);
}
