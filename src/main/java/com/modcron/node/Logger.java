// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The node log. The engine labels every line with namespace, flow, node, trace id and message id.
 */
public interface Logger {
  void debug(String message);

  void info(String message);

  void warn(String message);

  void error(String message, Throwable cause);

  default void error(String message) {
    error(message, null);
  }
}
