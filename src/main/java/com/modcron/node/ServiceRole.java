// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Which side of a connection a service of a type with both an {@link ServiceType#endpoint} and a
 * {@link ServiceType#link} takes: the value of its {@link ServiceType#roleField}. Since Node API
 * 0.10.
 */
public enum ServiceRole {
  /**
   * The service runs its endpoint: it owns a path on a flows listener and the far side connects.
   */
  LISTEN,

  /** The service runs its link: it connects out. */
  CONNECT
}
