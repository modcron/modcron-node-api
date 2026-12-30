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
 *
 * <p>A type names its provider in one of two ways: with {@link #authorizationUrl()} and {@link
 * #tokenUrl()}, or, when each service has a provider of its own, with {@link #discoverFromField()}.
 * A server does not load a type that has both, neither, or only one of the two URLs; that names a
 * field it does not have; that gives only one of {@link #signInField()} and {@link #signInValue()};
 * or that has {@link #scopes()} beside {@link #discoverFromField()}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface OAuth {
  /** The provider's authorise endpoint; empty (since 0.26) with {@link #discoverFromField()}. */
  String authorizationUrl() default "";

  /** The provider's token endpoint; empty (since 0.26) with {@link #discoverFromField()}. */
  String tokenUrl() default "";

  /**
   * The field holding the address of the service itself, when its provider is not known in advance:
   * the server asks that address, when someone signs in, where to sign in (RFC 9728, RFC 8414), and
   * no code of the plugin runs for it. The token is asked for that address (RFC 8707). {@link
   * #scopes()} stays empty: the person signing in chooses from the scopes the service offers, and
   * {@link #scopesField()} names those chosen beforehand. The client id may be left empty: the
   * server then registers itself at the provider, if the provider allows it. The server does not
   * follow every address it is told: a private one only for a service that is itself at a private
   * address (or if the server's settings allow it), a link-local one not at all. Empty for a type
   * with fixed URLs.
   *
   * @since 0.26
   */
  String discoverFromField() default "";

  /**
   * The field that says whether a service signs in, for a type whose services may also work without
   * (with a key, say): a service signs in only while this field has the value {@link
   * #signInValue()}. Any other is a service without {@code @OAuth}: {@link NodeHost#service} gives
   * its settings, and {@link NodeHost#accessToken} throws a {@link NodeError}. A service saved
   * before the field existed has the field's default value: make the default the way that worked
   * before. Empty: every service of the type signs in.
   *
   * @since 0.26
   */
  String signInField() default "";

  /**
   * The value of {@link #signInField()} with which a service signs in; set exactly when that
   * field is set.
   *
   * @since 0.26
   */
  String signInValue() default "";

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
