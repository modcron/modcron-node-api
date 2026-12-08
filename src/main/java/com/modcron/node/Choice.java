// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * One choice of a SELECT or MULTISELECT field whose choices come live (since Node API 0.6; {@link
 * Field#optionsFrom()}): the value saved, the words shown, and an optional line under them.
 *
 * @param value what the field saves when chosen
 * @param label what the form shows; null or empty: the value
 * @param description a line under it, or null
 */
public record Choice(String value, String label, String description) {
  public Choice {
    java.util.Objects.requireNonNull(value, "value");
  }

  /** A choice shown as its value. */
  public static Choice of(String value) {
    return new Choice(value, null, null);
  }

  /** A choice with its own words. */
  public static Choice of(String value, String label) {
    return new Choice(value, label, null);
  }
}
