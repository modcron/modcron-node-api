// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.InputStream;

/** The stream a {@link StreamNode} reads: one stream reaching one of its stream inputs. Since Node API 0.6. */
public interface StreamIn {
  /** The stream input it reached. */
  String input();

  /** The message the stream started from: what the node's messages about it descend from. */
  Message origin();

  /** What the stream says about itself (name, content type, length). */
  StreamInfo info();

  /**
   * The bytes, in order. A read waits until bytes come; -1 at the clean end. After the stream was
   * taken down a read throws {@link StreamFailed}. Closing it before the end is fine: the engine
   * drops the rest, so the writer is never kept waiting.
   */
  InputStream body();
}
