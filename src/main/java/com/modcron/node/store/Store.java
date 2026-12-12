// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.store;

import java.time.Duration;
import java.util.Optional;
import java.util.function.UnaryOperator;
import tools.jackson.databind.JsonNode;

/**
 * A store a node uses (since Node API 0.11): records of a text key and a JSON value, kept on disk
 * by the server and shared by every flow that names the store. A node gets one from {@link
 * com.modcron.node.NodeHost#store}, only for a name its {@link com.modcron.node.FieldKind#STORE}
 * fields hold. Values are copied in and out.
 *
 * <p>Every refusal is a {@link StoreRefused} in words, so a node that leaves it uncaught sends the
 * message to its error output with a reason a person can act on: the store is full, a value is too
 * large, a version no longer matches, or the store is not there. A write the store refuses changes
 * nothing.
 */
public interface Store {

  /** The longest key, in characters. */
  int MAX_KEY_LENGTH = 256;

  /** The largest value, in bytes of JSON. */
  int MAX_VALUE_BYTES = 256 * 1024;

  /**
   * The store's name as the node's field holds it: {@code orders} for a store of the node's
   * namespace, {@code server/orders} for a store of the server.
   */
  String name();

  /** The value of a key, or empty. */
  default Optional<JsonNode> get(String key) throws StoreRefused {
    return record(key).map(StoreRecord::value);
  }

  /** The record of a key (its value, when written, when forgotten, its version), or empty. */
  Optional<StoreRecord> record(String key) throws StoreRefused;

  /** Whether the key has a record. */
  default boolean has(String key) throws StoreRefused {
    return record(key).isPresent();
  }

  /** Sets a key's value, replacing what it had, with the store's default "forget after". */
  default StoreRecord put(String key, JsonNode value) throws StoreRefused {
    return put(key, value, null, null);
  }

  /**
   * Sets a key's value, replacing what it had.
   *
   * @param forgetAfter null: the store's default ("forget after" in its settings, often never)
   * @param ifVersion null, or the version the record must still have (0: it must not exist)
   * @return the record as written
   * @throws StoreRefused {@code VERSION_CONFLICT} when the record no longer has {@code ifVersion};
   *     {@code FULL} or {@code VALUE_REFUSED} as for any write
   */
  StoreRecord put(String key, JsonNode value, Duration forgetAfter, Long ifVersion)
      throws StoreRefused;

  /**
   * Sets a key's value only if it has none, in one write.
   *
   * @return true if it was set, false if the key already had a record (which stays as it was)
   */
  boolean putIfAbsent(String key, JsonNode value, Duration forgetAfter) throws StoreRefused;

  /**
   * Removes a key. Always allowed, however full the store is.
   *
   * @return whether it had a record
   */
  boolean delete(String key) throws StoreRefused;

  /**
   * Removes a key only if its record still has {@code ifVersion}.
   *
   * @return whether it had a record
   * @throws StoreRefused {@code VERSION_CONFLICT} when the record changed or went since
   */
  boolean delete(String key, long ifVersion) throws StoreRefused;

  /**
   * Adds {@code by} to a number, in one write, so two at once never lose a count.
   *
   * @param field null for the value itself, else a field of the value ({@code hits}, {@code
   *     counts.home}), made when absent
   * @param start what a missing record starts from; null: a missing record stays missing and the
   *     answer is empty
   * @param forgetAfter null: a record keeps its own "forget after" moment (a new one gets the
   *     store's default); given: the record is forgotten this long after this increment
   * @return the new number, or empty when the record was missing and {@code start} is null
   */
  Optional<JsonNode> increment(
      String key, String field, double by, JsonNode start, Duration forgetAfter)
      throws StoreRefused;

  /**
   * Changes a record in one step: {@code change} gets the value (null when missing) and gives the
   * new one (null deletes it). It runs on the caller's worker, and may run more than once: again if
   * the record changed meanwhile, up to a few times, then the store refuses in words ({@code
   * VERSION_CONFLICT}). So it must have no effects of its own. An {@link IllegalArgumentException}
   * it throws comes back as {@code VALUE_REFUSED} with its words.
   *
   * @return the record as written, or empty when deleted or left missing
   */
  Optional<StoreRecord> update(String key, UnaryOperator<JsonNode> change, Duration forgetAfter)
      throws StoreRefused;

  /**
   * The records a query finds, in its order, at most its limit; {@link Found#cut} says whether more
   * matched, so a node can tell "all of them" from "the first N".
   */
  Found find(StoreQuery query) throws StoreRefused;

  /** How many records a query matches (its limit and order do not apply). */
  long count(StoreQuery query) throws StoreRefused;
}
