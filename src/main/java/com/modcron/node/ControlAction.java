// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a control action: a public no-argument method on the node class that a control node or
 * Operate can perform. What it changes is runtime only and returns to the configured value on
 * reset.
 *
 * <p>The action runs at once, on the caller's thread, and may run while the node is handling a
 * message: it must be thread-safe (for example change an atomic field that {@code onMessage}
 * reads). It is the one exception to "a node never handles two things at once".
 *
 * <p>The method returns {@code void}, or (since Node API 0.11) an {@link ActionAnswer} for whoever
 * pressed it.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ControlAction {
  /** The action name, for example "increase". */
  String value();

  String description() default "";

  /**
   * The words people see for the action (since Node API 0.6), such as "Generate key"; empty: the
   * name, title-cased.
   */
  String label() default "";

  /**
   * The access a key needs to perform it (since Node API 0.11): {@link ActionLevel#OPERATE}, the
   * default, as for every node action; {@link ActionLevel#CONFIGURE} for one whose answer is a
   * secret, such as a pairing code; {@link ActionLevel#CREDENTIAL_UPKEEP} (since 0.13) for one
   * that keeps up the node's or its service's own credentials or the keys it trusts. A key below it is refused (403) in words;
   * a Control node may perform it, as its flow was deployed by a Configure key.
   */
  ActionLevel level() default ActionLevel.OPERATE;
}
