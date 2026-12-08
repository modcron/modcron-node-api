// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** How {@link FileRef#write(WriteMode, FileWriter)} writes a file. */
public enum WriteMode {
  /**
   * The file as a whole is replaced once the write has completed: written to a new file beside it
   * and moved into place in one step, so a reader never sees half of it, and a failed write leaves
   * the old file as it was. A symbolic link at the name is replaced by the file, never written
   * through.
   */
  REPLACE,
  /**
   * Written to the end of the file, which is made if it does not exist; in place, so a failed
   * append may leave a partial last part.
   */
  APPEND,
  /**
   * A new file, put in place once the write has completed; refused if one of that name exists
   * already. A failed write leaves no file.
   */
  CREATE_NEW
}
