// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.InputStream;
import java.nio.ByteBuffer;

/** Named binary data carried by a message. Fixed once created. */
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
}
