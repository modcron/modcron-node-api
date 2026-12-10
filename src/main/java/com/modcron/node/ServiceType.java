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

  String description() default "";

  /** A Tabler outline icon name. */
  String icon() default "";

  /**
   * The endpoint a service of this type runs (since Node API 0.8): a handler that owns one path on
   * a flows listener and hands requests to the nodes that name the service (its members, {@link
   * Served}). The listener and path are fields of the service's settings, declared as a trigger's
   * are ({@code @Field(kind = LISTENER, pathField = "path")}). The engine runs one instance per
   * service, only while at least one deployed node names it; the default, {@code
   * ServiceEndpoint.class}, is none.
   */
  @SuppressWarnings("rawtypes")
  Class<? extends ServiceEndpoint> endpoint() default ServiceEndpoint.class;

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
