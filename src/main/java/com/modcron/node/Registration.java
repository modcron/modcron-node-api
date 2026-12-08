// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** A listener or schedule registration; closing it stops it. */
public interface Registration extends AutoCloseable {
  @Override
  void close();
}
