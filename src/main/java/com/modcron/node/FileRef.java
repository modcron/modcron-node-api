// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.InputStream;
import java.time.Instant;

/**
 * A file or directory inside one of the server's file areas, named by the area and a path inside it
 * (never an absolute path); or, where the server allows any path ({@code
 * modcron.files.allow-any-path}), a whole path from the root, with an empty {@link #area()}. Every
 * use is checked again: nothing outside the area is reached, a symbolic link pointing out of it
 * included. Content is read and written as streams only; a node that needs the content in memory
 * reads it with a bound of its own, and says the bound.
 */
public interface FileRef {
  /** The area's name; empty for a whole path (where the server allows any path). */
  String area();

  /**
   * The path inside the area, with / between its parts; empty for the area itself. For a whole path
   * (empty {@link #area()}), the path from the root.
   */
  String path();

  /** As written in a node's config: {@code area:path}, or a whole path as it is. */
  default String text() {
    return area() + ":" + path();
  }

  boolean exists() throws NodeError;

  boolean isDirectory() throws NodeError;

  /** In bytes; 0 for a directory or a file that does not exist. */
  long size() throws NodeError;

  /** When it was last changed; null if it does not exist. */
  Instant modified() throws NodeError;

  /** Reads the file; the caller closes the stream. */
  InputStream read() throws NodeError;

  /**
   * Writes the file: {@code body} writes to the stream it is given, and the file is put in place
   * only if it returns normally (closing is not saying a write is complete). For
   * {@link WriteMode#REPLACE} and {@link WriteMode#CREATE_NEW} a failed write (the body throws, the
   * disk fills, the free-space floor is reached) leaves the file as it was and nothing beside it;
   * {@link WriteMode#APPEND} writes in place and cannot be undone: a failed append may leave a
   * partial last part. Refused in words when the area's disk is below its free-space floor.
   */
  void write(WriteMode mode, FileWriter body) throws NodeError;

  /**
   * A page of this directory's entries in name order, from the first name after {@code after}
   * (null: from the start), at most {@code max} (1 to 1,000).
   */
  FilePage list(String after, int max) throws NodeError;

  /** Deletes the file, or an empty directory; a symbolic link is removed, not what it points to. */
  void delete() throws NodeError;

  /**
   * Moves it to {@code to}, in this area or another this node may use; refused if {@code to}
   * exists.
   */
  void moveTo(FileRef to) throws NodeError;
}
