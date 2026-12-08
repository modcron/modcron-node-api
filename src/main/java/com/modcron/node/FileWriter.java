// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.OutputStream;

/**
 * What a node writes to a file (see {@link FileRef#write(WriteMode, FileWriter)}): the engine gives
 * it the stream and puts the file in place only if this returns normally.
 */
@FunctionalInterface
public interface FileWriter {
  void writeTo(OutputStream out) throws Exception;
}
