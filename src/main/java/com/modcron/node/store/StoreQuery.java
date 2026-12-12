// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.store;

import java.util.List;
import java.util.Locale;
import tools.jackson.databind.JsonNode;

/**
 * What {@link Store#find} and {@link Store#count} look for (since Node API 0.11): every condition
 * must hold.
 *
 * @param prefix only keys starting with it; null for any
 * @param conditions tests of fields of the value
 * @param textContains only records with this text in any text of the value (case-insensitive); null
 *     for any
 * @param sortBy {@code key} (the default), {@code updatedAt}, or a field of the value (records
 *     without it last)
 * @param descending largest first
 * @param limit at most this many records (0: {@link #DEFAULT_LIMIT}; at most {@link #MAX_LIMIT})
 */
public record StoreQuery(
    String prefix,
    List<Condition> conditions,
    String textContains,
    String sortBy,
    boolean descending,
    int limit) {

  /** The most records one find returns. */
  public static final int MAX_LIMIT = 10_000;

  /** The limit when none is given. */
  public static final int DEFAULT_LIMIT = 100;

  public StoreQuery {
    conditions = conditions == null ? List.of() : List.copyOf(conditions);
    if (sortBy == null || sortBy.isBlank()) sortBy = "key";
    if (limit <= 0) limit = DEFAULT_LIMIT;
    if (limit > MAX_LIMIT)
      throw new IllegalArgumentException(
          "A find returns at most " + MAX_LIMIT + " records, not " + limit);
    if (textContains != null && textContains.isEmpty()) textContains = null;
  }

  /** Every record, by key, up to the default limit. */
  public static StoreQuery all() {
    return new StoreQuery(null, List.of(), null, "key", false, DEFAULT_LIMIT);
  }

  /** The records whose keys start with {@code prefix}, by key, up to the default limit. */
  public static StoreQuery prefix(String prefix) {
    return new StoreQuery(prefix, List.of(), null, "key", false, DEFAULT_LIMIT);
  }

  /** How a condition compares. */
  public enum Op {
    EQ,
    NE,
    LT,
    LE,
    GT,
    GE,
    /** Text containing the value (case-insensitive), or a list holding it. */
    CONTAINS,
    EXISTS,
    NOT_EXISTS;

    /** From {@code eq}, {@code =}, {@code not-exists} and the like. */
    public static Op of(String s) {
      String t = s.strip().toLowerCase(Locale.ROOT).replace('-', '_');
      return switch (t) {
        case "=", "==", "eq" -> EQ;
        case "!=", "≠", "<>", "ne" -> NE;
        case "<", "lt" -> LT;
        case "<=", "≤", "le", "lte" -> LE;
        case ">", "gt" -> GT;
        case ">=", "≥", "ge", "gte" -> GE;
        case "contains" -> CONTAINS;
        case "exists" -> EXISTS;
        case "not_exists", "notexists", "does_not_exist" -> NOT_EXISTS;
        default ->
            throw new IllegalArgumentException(
                "'"
                    + s
                    + "' is not a comparison: use =, ≠, <, ≤, >, ≥, contains, exists or"
                    + " not-exists");
      };
    }
  }

  /**
   * One test of a field of the value.
   *
   * @param path a field of the value: {@code status}, {@code customer.name}, {@code items[0].sku};
   *     empty for the value itself
   * @param op how it compares
   * @param value what it is compared with (unused for exists and not-exists)
   */
  public record Condition(String path, Op op, JsonNode value) {
    public Condition {
      path = path == null ? "" : path.strip();
      if (op == null) throw new IllegalArgumentException("A condition needs a comparison");
      if (op != Op.EXISTS && op != Op.NOT_EXISTS && value == null)
        throw new IllegalArgumentException(
            "The condition on '" + path + "' needs a value to compare with");
    }
  }
}
