// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Describes one field of a node config record: how the configuration window shows it. */
@Target(ElementType.RECORD_COMPONENT)
@Retention(RetentionPolicy.RUNTIME)
public @interface Field {
  String label() default "";

  /**
   * Help for the field: one or two sentences by default. Where more is truly needed it may use the
   * same small subset of plain text as {@link NodeType#description()} (a blank line starts a
   * paragraph, {@code "- "} a list item, {@code `code`} in backticks; nothing else); the editor
   * shows the first paragraph and a "More" toggle for the rest. Since Node API 0.13 for the
   * subset.
   */
  String help() default "";

  /** AUTO picks the kind from the Java type. */
  FieldKind kind() default FieldKind.AUTO;

  boolean required() default false;

  /** The default value as JSON text, for example {@code "10"} or {@code "\"GET\""}. */
  String defaultValue() default "";

  /**
   * The value the editor gives this field when it creates a new node, as JSON text, where it
   * differs from {@link #defaultValue}: so a new behaviour can be the default for new nodes while a
   * saved node without the field keeps {@code defaultValue} (the engine never uses this one).
   * Empty: new nodes get {@code defaultValue}. Since Node API 0.6.
   */
  String newNodeValue() default "";

  /** The choices of a SELECT field. */
  String[] options() default {};

  /**
   * The words the form shows for each of {@link #options()}, in the same order (since Node API
   * 0.25): {@code options = {"to-payload"}, optionLabels = {"To payload"}}. What is saved is always the
   * option; a problem of the draft check lists both, {@code to-payload (To payload)}. Empty: the
   * options themselves are shown. As many as there are options, or the node type does not load.
   */
  String[] optionLabels() default {};

  /** For CODE: "javascript", "json", "text". */
  String language() default "";

  /** Show this field only when another field has a value: {@code "otherField=value"}. */
  String showWhen() default "";

  /** For NODE and NODES: the node type ids a chosen node may have; empty for any. */
  String[] nodeTypes() default {};

  /** For NODE and NODES: only processing nodes may be chosen, not triggers. */
  boolean processingOnly() default false;

  /** For NODE_ACTION: the name of the NODE field whose chosen node's actions are offered. */
  String actionsOf() default "";

  /**
   * For LISTENER: the field holding the path the node listens on. With it, the draft check refuses
   * a path on an extra listener (free paths) that a node in another namespace already claims.
   */
  String pathField() default "";

  /** For LISTENER: the field holding the HTTP method; empty, "*" or "ANY" values mean any. */
  String methodField() default "";

  /** For LISTENER: the path is a WebSocket path (WebSocket and HTTP paths are separate). */
  boolean webSocket() default false;

  /**
   * For SOCKET: the protocol the node listens with, {@code "tcp"} or {@code "udp"}; empty for
   * either. The draft check refuses a socket of the other protocol, and the picker offers only
   * those. Since Node API 0.6.
   */
  String protocol() default "";

  /** For SERVICE: the service type id a chosen service must have. */
  String serviceType() default "";

  /**
   * In a service type's settings: a value that must differ between two services (an MQTT client id:
   * two connections with one id push each other off the broker). Duplicating a service leaves it
   * empty, and the duplicate's report asks for a new one.
   */
  boolean notCopiedOnDuplicate() default false;

  /**
   * True if the field's text may hold {@code {{path}}} templates (see paths.md), so the window can
   * offer and highlight them. For TEXT, MULTILINE, JSON, KEY_VALUE and LIST (each item) fields.
   */
  boolean templates() default false;

  /**
   * True if what this field gives (a rendered template, or the value a PATH field reads) is written
   * into the message, as Template's text and Change's value are (since Node API 0.19). The draft
   * check then warns when the field names a secret ({@code secrets.name}): the secret's value is
   * message data from then on, shown by the message log and Debug and kept with waiting messages.
   * Without it, no such warning is given for the field.
   */
  boolean intoMessage() default false;

  /**
   * True if what this field gives is kept in the node's context (since Node API 0.19), as Filter's
   * value and key paths are: kept across messages, saved with the context and shown wherever
   * context is shown. The draft check then warns when the field names a secret.
   */
  boolean intoContext() default false;

  /**
   * For SELECT and MULTISELECT (since Node API 0.6): the choices come live from the node type's
   * {@code options(source, config, form)}, called with this source name when a configuration form
   * is open (never by a deploy, simulate or the draft check). {@link #options()}, if also given, is
   * the list shown when the live one cannot be had.
   */
  String optionsFrom() default "";

  /**
   * For a field with {@link #optionsFrom()} or {@link #paramsFrom()} (since Node API 0.6): the
   * other fields its list depends on, such as the service; the form asks again when one changes.
   */
  String[] optionsDependOn() default {};

  /**
   * For PARAMS (since Node API 0.6): the source name the node type's {@code params(source, config,
   * form)} is called with, for the parameters the form draws one input each for.
   */
  String paramsFrom() default "";

  /**
   * For CODE (since Node API 0.13): ready-made pieces of code the editor offers in an Insert menu
   * above the field, listed by {@link Snippet#group()} in this order. As many as are useful,
   * grouped; a label is unique within its group and each has code (checked in the node's own test
   * with the kit's {@code CodeHelp.check}, never by the server). Empty: no Insert menu.
   */
  Snippet[] snippets() default {};

  /**
   * For CODE (since Node API 0.13): a short reference shown in a collapsible panel beside the
   * editor: what the code can use and what it returns. Written in the help text subset (blank line
   * = paragraph, {@code ## } heading, {@code - } list, backticks for code), at most about 25 lines.
   * Empty: no panel.
   */
  String reference() default "";
}
