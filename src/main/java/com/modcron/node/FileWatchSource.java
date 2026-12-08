// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.function.Consumer;

/**
 * The engine-provided watch of a folder in a file area, for triggers (plugins never run their own
 * watchers). Changes are reported once they have settled; where the system cannot tell of changes
 * (its watch limit reached, a network file system) the folder is looked at every {@link
 * WatchOptions#pollEvery()} instead, and the node's status says so. A watch ends when the trigger
 * stops, or when it is closed.
 */
public interface FileWatchSource {
  /**
   * Watches {@code folder}; what is there when the watch starts is not reported.
   *
   * @throws NodeError in words, if the folder is not one this node may use or is not a folder
   */
  Registration watch(FileRef folder, WatchOptions options, Consumer<FileChange> on)
      throws NodeError;
}
