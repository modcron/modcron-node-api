// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as a node type and carries its descriptor. The class implements {@link ProcessNode}
 * or {@link TriggerNode} and has a public no-argument constructor.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface NodeType {
  /** {@code [a-z][a-z0-9-]*}. Permanent: it is stored in configurations. */
  String id();

  /** Shown in the palette. */
  String name();

  /**
   * A shorter name for tight places such as a node on the canvas, for example "JS f()". Empty: the
   * name is used.
   */
  String shortName() default "";

  /**
   * One or two sentences, at most 160 characters, for a person choosing a node: what it does, and
   * nothing else. Shown in the palette, under the node's name at the top of its help and in the
   * catalogue of plugins. Empty: the first sentence of the {@link #description} is shown instead
   * (so a plugin written before Node API 0.13 reads as it did). Since Node API 0.13.
   */
  String summary() default "";

  /**
   * The full reference for people and agents, written in paragraphs. Plain text with a small fixed
   * subset: a blank line starts a new paragraph; a line starting with {@code "## "} is a heading; a
   * line starting with {@code "- "} is a list item; {@code `code`} in backticks is code. Nothing
   * else (no links, tables or HTML): anything more shows as typed. The first paragraph, before any
   * heading, is two to four sentences a person can stop after. Headings, in this order and used only
   * when there is something to say: {@code ## What it does}, {@code ## Input}, {@code ## Output},
   * {@code ## Settings} (only what the fields' help cannot say), {@code ## Limits}, {@code ##
   * Errors}, {@code ## Good to know}. Leave out {@code ## What it does} when it would only repeat
   * the first paragraph; one heading of the type's own is allowed (after Output) where a feature
   * would swamp Input, such as {@code ## Stores}. Agents get the text as written, so it should read
   * well as plain text too. A plugin's tests can check the texts with {@code HelpTexts.check} in
   * {@code modcron-node-testing}.
   */
  String description() default "";

  /**
   * Palette group (the API says category): one of the server's built-in group ids, as {@code GET
   * /node-categories} lists them, or a plugin's own id (labelled with {@link NodeCategory}). An id
   * from before the groups (triggers, logic, output, general) still works: the server lists the
   * type under a group of its own choosing.
   */
  String category() default "general";

  /**
   * Which of the palette's three parts (input, process, output) the type is listed under, in the
   * editor and in {@code GET /node-types} ({@code palettePart}). {@link PalettePart#AUTO} (the
   * default): the server works it out from the type's kind and outputs, so a type that never says
   * keeps being listed as before. Say it for a node whose job is to send the message somewhere else
   * but that also has an output (Link Out, File Write, MQTT Out, TCP Out). A value the type cannot
   * have (an input that is not a trigger, an output that is a trigger) is not refused: the server
   * uses {@code AUTO}. Since Node API 0.17.
   */
  PalettePart palettePart() default PalettePart.AUTO;

  /** A Tabler outline icon name, for example "adjustments-horizontal". */
  String icon() default "";

  /** Output names. The error output is implicit and never listed. */
  String[] outputs() default {"out"};

  /**
   * For a node type whose outputs depend on its config ({@code outputs(config)} overridden): one
   * plain sentence saying how they come about, for the catalogue, such as "One output per rule's
   * Output name, plus 'otherwise' unless it is switched off." At most 200 characters. Empty for
   * fixed outputs. Since Node API 0.3.
   */
  String outputsNote() default "";

  /** True only if handling a message has no effect outside Modcron. */
  boolean simulateSafe() default false;

  /** Must be true to use {@link NodeHost#control()}. */
  boolean actsOnNodes() default false;

  /**
   * True for a trigger whose message carries content that someone outside the server wrote: a
   * request body, a socket frame, a broker message, a chat message, a mail's subject or text. A
   * node that is unsafe when a stranger chooses its input (File Read choosing the file to read from
   * the message) can ask the draft check for such triggers before it ({@link
   * DraftView#outsideInputTriggersUpstream()}) and warn. Leave it false for triggers whose messages
   * hold nothing an outsider wrote: Schedule, Manual, File Watch, and pollers of the operator's own
   * data (a calendar, files, tables). Since Node API 0.3.
   */
  boolean takesOutsideInput() default false;

  /**
   * The node type's stream inputs: bytes in order, read by its {@link StreamNode#onStream} once per
   * stream reaching one (see {@link StreamNode}). Empty: none. Since Node API 0.6.
   */
  String[] streamInputs() default {};

  /**
   * A trigger that holds a caller owed one answer (HTTP In, a TCP request): the editor shows a
   * reply connector on the node, and any node of the flow may connect to it; a message arriving
   * there is matched to its caller through its history and handed to the {@link HeldCaller} the
   * trigger gave {@link TriggerHost#emitHeld}. The engine adds the message output {@code done}: one
   * message per finished exchange. Since Node API 0.6.
   */
  boolean replyConnector() default false;

  /**
   * The type's own default for the Workers engine setting (since Node API 0.10): how many workers a
   * node of this type runs when its Workers setting is not set (an Agent's 16: each run waits on
   * its worker). 0 or 1 (the default): one. Kept to the server's bound on workers; ignored for a
   * trigger. A type with more than one worker must be fine with messages handled out of order and
   * at once, as with the setting.
   */
  int workers() default 0;

  /**
   * A trigger that holds a caller owed one answer and can answer it with a stream: the editor shows
   * a stream reply connector on the node, the stream input {@value HeldCaller#STREAM_REPLY}, and a
   * stream output of the flow may connect to it. A stream arriving there is matched to its caller as
   * a reply message is (its origin descends from the request) and handed to {@link
   * HeldCaller#answer(Message, StreamIn)}. With or without {@link #replyConnector}: the first answer
   * to arrive, message or stream, answers the caller. The engine adds the message output {@code
   * done}. Since Node API 0.7.
   */
  boolean streamReply() default false;

  /**
   * The node type's stream outputs, opened by a message handler's result ({@link
   * Outputs#andStream}) or by a stream handler ({@link StreamOuts#open}). A stream output connects
   * only to a stream input. A node type with any stream input or output also has the message output
   * {@code ended}, added by the engine: one message each time a stream through the node ends. Since
   * Node API 0.6.
   */
  String[] streamOutputs() default {};

  /**
   * For a node type with streams: how long a stream through it may go without a byte moving (while
   * no reader is behind) before it is ended, in seconds; 0: the engine's default, 120. A node's
   * engine setting {@code streamIdleSeconds} overrides it. Since Node API 0.6.
   */
  int streamIdleSeconds() default 0;

  /**
   * True for a type that must run as one worker. An operator may run a processing node as several
   * workers (its engine setting {@code workers}): each its own instance with its own {@link
   * NodeHost}, each handling one message at a time, all taking from the node's one inbox, so
   * messages are handled at once and in no set order. Set this on a type for which that is wrong:
   * one that holds messages back ({@link Outputs#notYet}), looks into its inbox ({@link
   * NodeHost#inbox()}, {@code take}, {@code awaitNext}), or keeps state in its instance that must
   * see every message, such as a join, a batch or a delay; the draft check then refuses more than
   * one worker. A node's control actions run on one worker's instance (the first): a type whose
   * actions change its instance's state sets this too. Node context is one per node, shared by its
   * workers: a node that counts there uses the atomic update. Since Node API 0.6.
   */
  boolean oneWorker() default false;

  /**
   * False for a type kept only so that flows already holding it go on running: it is not offered
   * for new nodes (left out of the palette and marked so in the catalogue), and a node of it gets a
   * quiet hint naming {@link #replacedBy}. Its nodes run and deploy as any other. Since Node API
   * 0.9.
   */
  boolean palette() default true;

  /**
   * The type that replaces this one, for a type with {@code palette = false}: a type id of this
   * plugin, or {@code pluginId:typeId} for one in another plugin. Shown in the hint on its nodes,
   * by name when that type is installed. A type id never changes when a type moves between
   * plugins, so a moved type needs no replacement: it keeps its id. Since Node API 0.9.
   */
  String replacedBy() default "";
}
