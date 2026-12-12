// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * How a service is (since Node API 0.12): set for the service as a whole, never for one call.
 *
 * <p>A service's status is about the service: it cannot sign in, its key is refused, it cannot be
 * reached, its certificate is not trusted. A call that failed for its own reasons (a 404, one
 * mailbox that is forbidden, a message the server rejected) says so to that call only, as an error
 * of its message: it says nothing about the service.
 */
public enum ServiceHealth {
  /** Working, as far as is known: clears an earlier warning or error. */
  OK,
  /** Working, with something a person should look at (a refresh that failed but may heal). */
  WARNING,
  /** Not working: nodes using it will fail until a person acts (signs in again, fixes a key). */
  ERROR
}
