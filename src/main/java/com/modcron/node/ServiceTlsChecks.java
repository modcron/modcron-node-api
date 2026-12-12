// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Implemented by a service type's actions class (see {@link ServiceType#actions()}) whose service
 * may be set not to check the server's certificate (since Node API 0.12): the twin of {@link
 * ProcessNode#skipsTlsChecks}. Only when it says so for the service's settings does {@link
 * ServiceActionHost} give unverified TLS ({@link TlsTrust#UNVERIFIED}); the action's log then says
 * once that the service does not check certificates.
 *
 * @param <S> the service type's settings record
 */
public interface ServiceTlsChecks<S extends Record> {

  /**
   * Whether an action on a service with these settings connects without checking the server's
   * certificate (a setting such as "Don't check the server's certificate"). Asked once per action,
   * with the settings the action is given; quick, with no I/O.
   */
  boolean skipsTlsChecks(S settings);
}
