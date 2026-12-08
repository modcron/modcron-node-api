// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;

/**
 * The server's file areas this node's namespace may use (an operator names them as server settings;
 * every namespace an area is open to can read and write everything in it). Paths come from people
 * and messages, so each is checked here and at every use: an absolute path, a {@code ..} leading
 * out, or a symbolic link pointing out of the area is refused in words.
 *
 * <p>Where the operator allows any path (the server setting {@code modcron.files.allow-any-path},
 * off by default), {@link #file(String)} also takes a whole path from the root, such as {@code
 * /mnt/x/a.csv}, anywhere the server's process can reach apart from the server's own data; {@code
 * file("", path)} gives the same.
 */
public interface Files {
  /** The areas this node may use, by name. */
  List<String> areas();

  /** A file or directory in an area. */
  FileRef file(String area, String path) throws NodeError;

  /**
   * As {@link #file(String, String)}, from {@code area:path} (a {@link FieldKind#FILE} value); or a
   * whole path, where the server allows any path.
   */
  default FileRef file(String areaAndPath) throws NodeError {
    if (areaAndPath == null) throw new NodeError("No file given: write it as area:path.");
    int colon = areaAndPath.indexOf(':');
    if (colon <= 0)
      throw new NodeError(
          "'"
              + areaAndPath
              + "' does not name a file area: write it as area:path, such as files:in/a.csv.");
    return file(areaAndPath.substring(0, colon), areaAndPath.substring(colon + 1));
  }

  /** A node of a server with no file areas, or none open to its namespace. */
  Files NONE =
      new Files() {
        @Override
        public List<String> areas() {
          return List.of();
        }

        @Override
        public FileRef file(String area, String path) throws NodeError {
          throw new NodeError(
              "This server has no file area this flow may use: an operator names one with the"
                  + " server setting modcron.files.areas.<name>.path.");
        }
      };
}
