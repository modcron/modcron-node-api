// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.OutputStream;

/**
 * Writes a stream opened by a message handler's result ({@link Outputs#andStream}), on the stream's
 * own virtual thread. Write the bytes and return; the engine ends the stream when it returns. Its
 * writes wait while the nodes reading are behind. Since Node API 0.6.
 */
@FunctionalInterface
public interface StreamWriter {
  void write(OutputStream out) throws Exception;
}
