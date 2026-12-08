// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A problem found by validation.
 *
 * @param field the config field it concerns, or null for the node as a whole
 * @param line for a field holding code or text: the 1-based line it concerns, or null
 * @param column with a line: the 1-based column, or null
 */
public record Problem(
    Severity severity, String field, String message, Integer line, Integer column) {

  public Problem(Severity severity, String field, String message) {
    this(severity, field, message, null, null);
  }

  /** Blocks a deploy. */
  public static Problem error(String field, String message) {
    return new Problem(Severity.ERROR, field, message);
  }

  /** Blocks a deploy; at a line and column of a field holding code or text. */
  public static Problem error(String field, int line, int column, String message) {
    return new Problem(Severity.ERROR, field, message, line, column);
  }

  public static Problem warning(String field, String message) {
    return new Problem(Severity.WARNING, field, message);
  }
}
