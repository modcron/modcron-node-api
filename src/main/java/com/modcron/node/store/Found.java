// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.store;

import java.util.List;

/**
 * What {@link Store#find} found (since Node API 0.11).
 *
 * @param records the records, in the query's order, at most its limit
 * @param cut whether more records matched than the limit let through: then {@code records} are only
 *     the first of them (ask {@link Store#count} for how many, or narrow the query)
 */
public record Found(List<StoreRecord> records, boolean cut) {
  public Found {
    records = List.copyOf(records);
  }
}
