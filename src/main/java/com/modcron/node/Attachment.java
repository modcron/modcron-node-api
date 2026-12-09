// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Named binary data carried by a message. Fixed once created.
 *
 * <p>An attachment a node removed from a message (it emitted the message without it, or with new
 * content under the same name) is released from that message's history: the history entries that
 * carried it keep its description (name, content type, size, checksum, {@link #removedBy()}) but
 * not its data. Such an entry answers {@link #kept()} false, and reading its data throws {@link
 * AttachmentNotKept} in words. Test {@link #kept()} first where an attachment from history is
 * optional, without catching anything.
 */
public interface Attachment {
  String name();

  String contentType();

  long size();

  /** SHA-256, hex. */
  String checksum();

  /** Reads with no copy. */
  InputStream openStream();

  /** Reads with no copy. */
  ByteBuffer asReadOnlyBuffer();

  /** A copy, for editing. */
  byte[] copyBytes();

  /** The real array, with no copy. Trusted not to be modified; the engine checks afterwards. */
  byte[] bytesDoNotModify();

  /**
   * Whether this attachment's data is still kept: false for an entry of a message's history whose
   * attachment a later node removed (its readers then throw {@link AttachmentNotKept}).
   *
   * @since 0.8
   */
  default boolean kept() {
    return true;
  }

  /**
   * The name of the node that removed (or replaced) this attachment, when it is no longer kept
   * ({@link #kept()} false); null otherwise.
   *
   * @since 0.8
   */
  default String removedBy() {
    return null;
  }

  /**
   * Whether the node named by {@link #removedBy()} replaced this attachment with new content of the
   * same name (a transform, a re-encode, an encryption) rather than removing it.
   *
   * @since 0.8
   */
  default boolean replaced() {
    return false;
  }
}
