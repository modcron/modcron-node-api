// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The service exists but has no valid sign-in: it was never signed in, it was signed out, or the
 * provider refused to refresh its token. Thrown by {@link NodeHost#accessToken} and, for a service
 * type that signs in with {@link OAuth}, by {@link NodeHost#service}. It does not heal by itself:
 * someone has to sign the service in again. Test for it with {@code instanceof}; never parse the
 * words. A failure that may heal by itself (the provider could not be reached for a refresh) is a
 * plain {@link NodeError}, as is a service that does not exist.
 */
public class NeedsSigningIn extends NodeError {
  private static final long serialVersionUID = 1L;

  private final String service;

  /**
   * @param service the service's name
   * @param what the words for the operator
   */
  public NeedsSigningIn(String service, String what) {
    super(what);
    this.service = service;
  }

  /** The name of the service that needs signing in. */
  public String service() {
    return service;
  }
}
