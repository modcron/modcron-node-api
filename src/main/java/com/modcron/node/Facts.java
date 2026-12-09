// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;
import java.util.Objects;

/**
 * What a node type declares about a node of a given config in {@code facts(config)} (since Node API
 * 0.8): a few {@link Fact}s, none, or "it depends on code" ({@link #script()}).
 *
 * <p>Three cases, and the rules of the draft check treat each its own way:
 *
 * <ul>
 *   <li>{@link #of} the facts that hold: the node takes part in the rules.
 *   <li>{@link #none()}: none of the facts holds; the node is plain, and a rule passes over it.
 *   <li>{@link #script()}: what the node does depends on code someone wrote (a JS Function, a
 *       script): it may add or drop tags and messages, reorder them or call out. A rule that meets
 *       one on its way keeps quiet rather than guess.
 * </ul>
 *
 * Not declaring at all ({@code facts} returning null, the default, as every node type built before
 * 0.8 does) counts as {@link #script()}: the rules keep quiet around it, so a type that says
 * nothing about itself never causes a hint.
 */
public final class Facts {
  private static final Facts NONE = new Facts(List.of(), false);
  private static final Facts SCRIPT = new Facts(List.of(), true);

  private final List<Fact> facts;
  private final boolean script;

  private Facts(List<Fact> facts, boolean script) {
    this.facts = facts;
    this.script = script;
  }

  /** These facts hold. */
  public static Facts of(Fact... facts) {
    return of(List.of(facts));
  }

  /** These facts hold. */
  public static Facts of(List<Fact> facts) {
    List<Fact> copy = List.copyOf(facts);
    return copy.isEmpty() ? NONE : new Facts(copy, false);
  }

  /** None of the facts holds: the node is plain. */
  public static Facts none() {
    return NONE;
  }

  /** What the node does depends on code: rules keep quiet around it. */
  public static Facts script() {
    return SCRIPT;
  }

  /** The facts declared (empty for {@link #none()} and {@link #script()}). */
  public List<Fact> list() {
    return facts;
  }

  /** Whether what the node does depends on code. */
  public boolean isScript() {
    return script;
  }

  /** Whether this fact is declared. */
  public boolean has(Fact fact) {
    return facts.contains(fact);
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Facts f && f.script == script && f.facts.equals(facts);
  }

  @Override
  public int hashCode() {
    return Objects.hash(facts, script);
  }

  @Override
  public String toString() {
    return script ? "Facts[script]" : "Facts" + facts;
  }
}
