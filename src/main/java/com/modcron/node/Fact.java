// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Objects;

/**
 * One plain statement a node type makes about what a node of a given config does (since Node API
 * 0.8), declared in {@code facts(config)}. The draft check runs a small set of rules over the facts
 * and the wiring and gives <b>hints</b> (or, for some rules, warnings): a Stream that collects
 * until a tag nothing upstream adds, say. Rules name facts, never node types, so a plugin's node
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

  private Fact(String name, String tag) {
    this.name = name;
    this.tag = tag;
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

  /** The fact's name: {@code adds-tag}, {@code needs-order}, … (the factory's, in words). */
  public String name() {
    return name;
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
