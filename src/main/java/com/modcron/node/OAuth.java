// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares that a {@link ServiceType} signs in with OAuth 2 (authorisation code flow). The server
 * runs the sign-in, keeps the tokens and refreshes them; a node asks for a current access token
 * with {@link NodeHost#accessToken} and never sees the refresh token. URLs may refer to other
 * fields of the service as {@code {{field}}}, for example a Microsoft tenant.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface OAuth {
  String authorizationUrl();

  String tokenUrl();

  /** The default scopes asked for. */
  String[] scopes() default {};

  /**
   * A field whose value, when set, replaces {@link #scopes()}: a list of text (LIST) or one
   * space-separated text, so the owner can trim or extend what they consent to per service. Give it
   * the default scopes as its default value. Empty for fixed scopes.
   */
  String scopesField() default "";

  /** The field holding the client id of the owner's app registration. */
  String clientIdField() default "clientId";

  /** The (SECRET) field holding the client secret; empty for a public client. */
  String clientSecretField() default "clientSecret";

  /** Use PKCE. */
  boolean pkce() default true;
}
