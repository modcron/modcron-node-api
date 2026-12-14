// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Describes a service type: a named, typed set of settings and credentials that nodes share, such
 * as an MQTT broker or a signed-in account. Put it on a public record whose components carry {@link
 * Field} (secret parts with kind SECRET, kept in the secrets store). A node picks a service with a
 * field of kind {@link FieldKind#SERVICE} and reads it with {@link NodeHost#service}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ServiceType {
  /** [a-z][a-z0-9-]*, permanent: it is stored in configurations. */
  String id();

  String name();

  /**
   * One or two sentences, at most 160 characters, for a person choosing a service type: what it
   * connects to, and nothing else. Empty: the first sentence of the {@link #description} is shown
   * instead. Since Node API 0.13.
   */
  String summary() default "";

  /**
   * The full reference, written in paragraphs, in the same small subset of plain text as {@link
   * NodeType#description()}: a blank line starts a new paragraph, {@code "## "} a heading, {@code
   * "- "} a list item, {@code `code`} in backticks; nothing else.
   */
  String description() default "";

  /** A Tabler outline icon name. */
  String icon() default "";

  /**
   * The endpoint a service of this type runs (since Node API 0.8): a handler that owns one path on
   * a flows listener and hands requests to the nodes that name the service (its members, {@link
   * Served}). The listener and path are fields of the service's settings, declared as a trigger's
   * are ({@code @Field(kind = LISTENER, pathField = "path")}). The engine runs one instance per
   * service, only while at least one deployed node names it (for a type without a {@link #link}, a
   * node of a {@link Served} type); the default, {@code ServiceEndpoint.class}, is none.
   */
  @SuppressWarnings("rawtypes")
  Class<? extends ServiceEndpoint> endpoint() default ServiceEndpoint.class;

  /**
   * The link a service of this type runs (since Node API 0.10): one instance per service that holds
   * a connection out of the server for the nodes that name the service ({@link ServiceLink}). The
   * engine runs it only while at least one deployed node names the service, trigger or processing
   * node; the default, {@code ServiceLink.class}, is none.
   *
   * <p>A type may have both an endpoint and a link (one side listens, the other connects): it then
   * needs a {@link #roleField}, and each service runs the one its settings choose.
   */
  @SuppressWarnings("rawtypes")
  Class<? extends ServiceLink> link() default ServiceLink.class;

  /**
   * For a type with both an {@link #endpoint} and a {@link #link}: the settings field, of type
   * {@link ServiceRole}, that chooses which one a service runs (since Node API 0.10). A type with
   * both and none is refused when its plugin loads, as is a field that is not a {@code
   * ServiceRole}. A service with no value set runs the endpoint ({@link ServiceRole#LISTEN}).
   */
  String roleField() default "";

  /**
   * A top-level path prefix on the standard flows listener this type's endpoint claims (since Node
   * API 0.10): its services' paths are {@code /<prefix><path>} there, outside {@code
   * /hooks/<namespace>}, one server-wide space (a namespace service's path is then the server's,
   * not its namespace's), so a far side reaches it at an address without a namespace in it. On
   * another listener the path is {@code /<prefix><path>} too. [a-z][a-z0-9-]*, at most 32
   * characters, not {@code hooks}; one type per prefix on a server: a plugin whose type claims a
   * prefix another loaded type has is refused in words. Only for a type with an {@link #endpoint}.
   * Empty (the default) claims none.
   */
  String prefix() default "";

  /**
   * The type's actions (since Node API 0.12): a class with a public no-argument constructor whose
   * public {@link ControlAction} methods each take one {@link ServiceActionHost} of this type's
   * settings and return nothing or an {@link ActionAnswer}: "Test", say, which checks the service
   * works and answers what it found. A person performs them on the service (with the action's
   * {@link ActionLevel}); the engine never runs them on its own, and a test run never does.
   *
   * <p>"Test" must change nothing at the provider: it reads who is signed in or the server's
   * greeting; it never sends, creates or deletes. An action that finds the service failing answers
   * so in words; the service's status is set from the failures nodes and the engine see.
   * {@code Void.class} (the default): none of its own. A type that signs in with OAuth is offered
   * "Sign in again" by the server whatever its class holds.
   */
  Class<?> actions() default Void.class;

  /**
   * False for a service type kept only for services already set up: it is not offered for new
   * services (marked so in the catalogue), and its services work as before. Since Node API 0.9.
   */
  boolean palette() default true;

  /**
   * The service type that replaces this one, for a type with {@code palette = false}: a type id of
   * this plugin, or {@code pluginId:typeId} for one in another plugin. Since Node API 0.9.
   */
  String replacedBy() default "";
}
