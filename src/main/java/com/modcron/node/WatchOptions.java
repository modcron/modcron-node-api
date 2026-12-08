// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;

/**
 * How a folder is watched.
 *
 * @param recursive its sub-folders too
 * @param settle a new or changed file is reported once it has not changed for this long (a big copy
 *     or an upload is not reported half-written); at least 100 ms
 * @param pollEvery how often the folder is looked at when the system cannot tell of changes (its
 *     watch limit reached, a network file system); at least 1 s
 */
public record WatchOptions(boolean recursive, Duration settle, Duration pollEvery) {
  /** Not recursive, 2 s to settle, polling every 10 s where it must. */
  public static final WatchOptions DEFAULTS =
      new WatchOptions(false, Duration.ofSeconds(2), Duration.ofSeconds(10));

  public WatchOptions {
    settle = settle == null ? Duration.ofSeconds(2) : settle;
    pollEvery = pollEvery == null ? Duration.ofSeconds(10) : pollEvery;
    if (settle.toMillis() < 100) settle = Duration.ofMillis(100);
    if (pollEvery.toMillis() < 1000) pollEvery = Duration.ofSeconds(1);
  }
}
