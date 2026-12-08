// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** The engine-provided HTTP listener for triggers. Plugins never open their own ports. */
public interface HttpSource {
  /**
   * Starts listening on a path, relative to the namespace (for example {@code /orders}).
   *
   * @param method an HTTP method such as "POST", or "*" for any
   */
  Registration listen(String method, String path, HttpHandler handler);
}
