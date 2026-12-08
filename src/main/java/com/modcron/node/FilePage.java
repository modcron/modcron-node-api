// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;

/**
 * One page of a directory's entries, by name.
 *
 * @param entries at most the number asked for, in name order
 * @param next the name to ask from for the next page; null when this is the last
 */
public record FilePage(List<FileRef> entries, String next) {
  public FilePage {
    entries = List.copyOf(entries);
  }
}
