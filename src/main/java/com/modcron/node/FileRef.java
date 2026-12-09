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
   * only if it returns normally (closing is not saying a write is complete). For {@link
   * WriteMode#REPLACE} and {@link WriteMode#CREATE_NEW} a failed write (the body throws, the disk
   * fills, the free-space floor is reached) leaves the file as it was and nothing beside it; {@link
   * WriteMode#APPEND} writes in place and cannot be undone: a failed append may leave a partial
   * last part. Refused in words when the area's disk is below its free-space floor.
   *
   * <p>One writer of a file at a time: while a stream writes a file, the file is held, and another
   * stream's write, a message's write, a delete or a move of it is refused in words naming the
   * writer; messages appending to one file take turns, each written whole.
   */
  void write(WriteMode mode, FileWriter body) throws NodeError;

  /**
   * A page of this directory's entries in name order, from the first name after {@code after}
   * (null: from the start), at most {@code max} (1 to 1,000).
   */
  FilePage list(String after, int max) throws NodeError;

  /**
   * Deletes the file, or an empty directory; a symbolic link is removed, not what it points to.
   * Refused in words while a stream writes the file.
   */
  void delete() throws NodeError;

  /**
   * Moves it to {@code to}, in this area or another this node may use; refused if {@code to}
   * exists, and while a stream writes either. Onto the same file under another name it is refused
   * with a {@link NodeError} in words, and nothing changes.
   */
  void moveTo(FileRef to) throws NodeError;

  /**
   * As {@link #moveTo(FileRef)}, saying what to do when {@code to} exists (since Node API 0.8):
   * {@link IfExists#FAIL} is the one-argument call; {@link IfExists#REPLACE} replaces it in one
   * step, the old one staying whole until the new one is in place (a move to another disk is a copy
   * beside the target, then a rename over it). Refused with a {@link NodeError} in words, and
   * nothing changed, when {@code to} is a folder, while a stream writes either, or when the disk
   * has no room; onto the same file under another name, nothing is done, in words.
   *
   * @throws NodeError in words when it is refused or fails; {@link NotWhenSimulating} when
   *     simulating
   * @throws UnsupportedOperationException for {@link IfExists#REPLACE} on a server before Node API
   *     0.8 (a plugin built for 0.8 is not loaded there)
   */
  default void moveTo(FileRef to, IfExists ifExists) throws NodeError {
    if (ifExists == IfExists.FAIL) {
      moveTo(to);
      return;
    }
    throw new UnsupportedOperationException("This host does not replace files");
  }

  /**
   * Whether this and {@code other} are the same real file (since Node API 0.8): the same file
   * reached through a symbolic link, a hard link, overlapping areas, an area path and a whole path,
   * or another case on a disk that ignores case. For a file that does not exist yet, whether both
   * would name the same file: the same name in the same real folder (by the disk's rules for case).
   * Use it before changing a file by way of another (a copy or a move onto a name that may be the
   * same file).
   *
   * @throws NodeError in words when the server cannot tell (a folder it may not read)
   * @throws UnsupportedOperationException on a server before Node API 0.8 (a plugin built for 0.8
   *     is not loaded there)
   */
  default boolean sameFile(FileRef other) throws NodeError {
    throw new UnsupportedOperationException("This host cannot tell whether two files are the same");
  }

  /**
   * Copies the file to {@code to}, in this area or another this node may use (since Node API 0.8).
   * Whole or not at all: the copy is written beside the target and put in place only when complete.
   * Refused with a {@link NodeError} in words, and nothing copied, when {@code to} exists, when
   * this is a folder (folders are not copied), while a stream writes {@code to}, or while a stream
   * appends to this file ("copied" means the whole file). Onto the same file under another name it
   * is refused in words, and nothing changes. A stream that starts writing {@code to} during the
   * copy is refused.
   *
   * @throws NodeError in words when it is refused or fails; {@link NotWhenSimulating} when
   *     simulating
   * @throws UnsupportedOperationException on a server before Node API 0.8 (a plugin built for 0.8
   *     is not loaded there)
   */
  default void copyTo(FileRef to) throws NodeError {
    throw new UnsupportedOperationException("This host does not copy files");
  }

  /**
   * As {@link #copyTo(FileRef)}, saying what to do when {@code to} exists (since Node API 0.8):
   * {@link IfExists#FAIL} is the one-argument call; {@link IfExists#REPLACE} replaces it in one
   * step, the old one staying whole until the copy is complete. Refused with a {@link NodeError} in
   * words, and nothing changed, when {@code to} is a folder, besides the refusals of {@link
   * #copyTo(FileRef)}.
   *
   * @throws NodeError in words when it is refused or fails; {@link NotWhenSimulating} when
   *     simulating
   * @throws UnsupportedOperationException on a server before Node API 0.8 (a plugin built for 0.8
   *     is not loaded there)
   */
  default void copyTo(FileRef to, IfExists ifExists) throws NodeError {
    if (ifExists == IfExists.FAIL) {
      copyTo(to);
      return;
    }
    throw new UnsupportedOperationException("This host does not replace files");
  }
}
