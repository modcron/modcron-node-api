// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Objects;

/**
 * One plain statement a node type makes about what a node of a given config does (since Node API
 * 0.8), declared in {@code facts(config)}. The draft check runs a small set of rules over the facts
 * and the wiring and gives <b>hints</b> (or, for some rules, warnings): a Stream that collects
 * until a tag no node before it adds, say. Rules name facts, never node types, so a plugin's node
 * takes part by declaring what is true of it.
 *
 * <p>The set is closed: only the factories below make facts, and the engine's rules understand
 * these and no others. A new fact is an addition to the Node API (a new factory).
 *
 * <p>Declare a fact only when it is true for this config; when it depends on the message, do not
 * declare it. A File Write whose path takes something from the message does not declare {@link
 * #keepsLastStreamOnly()}, since each message may write a file of its own: the rule then keeps
 * quiet rather than nag a flow that is right.
 */
public final class Fact {
  private final String name;
  private final String tag;
  private final String since;

  private Fact(String name, String tag) {
    this(name, tag, "0.8");
  }

  private Fact(String name, String tag, String since) {
    this.name = name;
    this.tag = tag;
    this.since = since;
  }

  private static Fact tagged(String name, String tag) {
    if (tag == null || tag.isBlank()) throw new IllegalArgumentException("A tag is needed");
    return new Fact(name, tag);
  }

  /** The node may end a message without passing anything on (a filter, a drop on a rule). */
  public static Fact mayDrop() {
    return new Fact("may-drop", null);
  }

  /** The node holds messages back and lets them go later or together (a delay, a batch, a join). */
  public static Fact holdsBack() {
    return new Fact("holds-back", null);
  }

  /** The node puts this tag on (some of) the messages it passes on. */
  public static Fact addsTag(String tag) {
    return tagged("adds-tag", tag);
  }

  /**
   * The node needs a message carrying this tag to come, to do what it is set to do (a Stream that
   * collects until a closing tag).
   */
  public static Fact needsTag(String tag) {
    return tagged("needs-tag", tag);
  }

  /** The node's result depends on the order messages reach it (an append, a collect). */
  public static Fact needsOrder() {
    return new Fact("needs-order", null);
  }

  /** The node calls a service or a machine outside the server. */
  public static Fact callsOut() {
    return new Fact("calls-out", null);
  }

  /** Each message the node takes becomes a stream of its own on its stream output. */
  public static Fact streamPerMessage() {
    return new Fact("stream-per-message", null);
  }

  /**
   * Each stream the node takes replaces what the one before wrote (a file written whole), so of
   * several streams only the last one's content stays.
   */
  public static Fact keepsLastStreamOnly() {
    return new Fact("keeps-last-stream-only", null);
  }

  /**
   * A caller comes in with this node's messages: someone outside waits on the connection the
   * message came by (an HTTP request, an MCP tool call). Declared whatever the node does about
   * answering. Since Node API 0.9.
   */
  public static Fact holdsCaller() {
    return new Fact("holds-caller", null, "0.9");
  }

  /**
   * The node answers the caller its message came with, as a node of its own rather than a reply
   * connector; no standard node does since HTTP Response was removed (0.10), but a plugin's may.
   * Since Node API 0.9.
   */
  public static Fact answersCaller() {
    return new Fact("answers-caller", null, "0.9");
  }

  /** The fact's name: {@code adds-tag}, {@code needs-order}, … (the factory's, in words). */
  public String name() {
    return name;
  }

  /**
   * The Node API version this fact came in ({@code "0.8"}, {@code "0.9"}). A node type built for an
   * older Node API could not declare it, so its silence about the fact says nothing: the draft
   * check takes such a type as "can't tell" for it, never as a definite no, and a newer fact never
   * turns an older plugin's flow into a problem. Since Node API 0.9.
   */
  public String since() {
    return since;
  }

  /** The tag of {@code adds-tag} and {@code needs-tag}; null for the others. */
  public String tag() {
    return tag;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Fact f && f.name.equals(name) && Objects.equals(f.tag, tag);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, tag);
  }

  @Override
  public String toString() {
    return tag == null ? name : name + "(" + tag + ")";
  }
}
