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
}
