// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Questions a node type's validate step may ask about the draft. It never walks the flow itself.
 */
public interface DraftView {
  /**
   * Whether the server has an HTTP listener for flows of that name. Null or blank means the
   * standard listener, which always exists.
   */
  default boolean listenerExists(String name) {
    return name == null || name.isBlank() || "default".equals(name);
  }

  /**
   * Whether a node of this type is reachable from this node, following connections.
   *
   * @deprecated since 0.9: a check that names another node type misses a plugin's node that does
   *     the same. Ask by fact instead: {@link #downstreamHas(Fact)}.
   */
  @Deprecated(since = "0.9", forRemoval = true)
  boolean reachableDownstream(String nodeTypeId);

  /**
   * Whether a node of this type is before this node, following connections.
   *
   * @deprecated since 0.9, as {@link #reachableDownstream(String)}: ask {@link #upstreamHas(Fact)}.
   */
  @Deprecated(since = "0.9", forRemoval = true)
  boolean reachableUpstream(String nodeTypeId);

  /**
   * What a search of the flow for a fact found (since Node API 0.9): {@link #YES} a node there
   * declares it; {@link #NO} none does and every node on the way declares its facts; {@link
   * #CANT_TELL} none declares it, but a node on the way declares nothing or depends on code ({@link
   * Facts#script()}), so it might: a check should then keep quiet.
   *
   * <p>More values may come in a later release: act on {@code == YES} and {@code == NO} and treat
   * anything else as can't tell; do not write an exhaustive {@code switch} over it.
   */
  enum Reach {
    YES,
    NO,
    CANT_TELL
  }

  /**
   * Whether a node reached from this one, following message connections (through uses of
   * components, as the flow runs), declares {@code fact}: {@code
   * downstreamHas(Fact.answersCaller())} asks whether anything downstream answers this node's
   * callers. Since Node API 0.9; a server before it answers {@link Reach#CANT_TELL}.
   */
  default Reach downstreamHas(Fact fact) {
    return Reach.CANT_TELL;
  }

  /** As {@link #downstreamHas(Fact)}, following connections back to the nodes upstream. */
  default Reach upstreamHas(Fact fact) {
    return Reach.CANT_TELL;
  }

  /**
   * The names of the triggers before this node, following connections within this flow, whose
   * node type declares {@link NodeType#takesOutsideInput()}: their message carries content that
   * someone outside the server wrote. Each once; empty if none (and for a draft view that does not
   * know).
   */
  default java.util.List<String> outsideInputTriggersUpstream() {
    return java.util.List.of();
  }

  boolean secretExists(String name);

  /**
   * The server's location as the node will have it ({@code host.location()}, since Node API 0.5):
   * for a check such as "no place given here, and the server has none". Empty when not set.
   */
  default java.util.Optional<GeoPoint> location() {
    return java.util.Optional.empty();
  }

  /**
   * The script folders the node's namespace may run scripts from ({@code host.scripts()}, since
   * Node API 0.6), sorted: for a check such as "this server has no script folders" or "no folder
   * 'x' here" before a deploy. Empty when none (and on a host from before 0.6).
   */
  default java.util.List<String> scriptFolders() {
    return java.util.List.of();
  }

  /**
   * The server's working memory in bytes, as the node will have it ({@code host.memory().share()}):
   * for a warning such as "the largest file, 64 MiB, is more than this server can hold at once (16
   * MiB of working memory)". Never refuse a config on it: the server's memory can change. 0 when
   * not known. Since Node API 0.7.
   */
  default long workingMemory() {
    return 0;
  }

  /**
   * The Workers engine setting of the node being checked: how many workers an operator set it to
   * run, each its own instance taking from the one inbox (see {@link NodeType#oneWorker()}). 1 when
   * not set, for a trigger, or on a host without the information. For a check such as "Waits for
   * the answer cannot run with several workers", given as the node's own problem. A value the
   * server refuses (below 1, above its bound) is the engine's to report, not the node's. Since Node
   * API 0.9.
   */
  default int workers() {
    return 1;
  }

  boolean variableExists(String name);

  /**
   * The settings of a service in this draft, as {@code host.service(name, type)} would give them to
   * a running node, but without its secrets: a secret field is always null. For a check such as "this
   * service does not keep messages while the connection is away".
   *
   * <p>Null when there is none of that name and type for this node: none in its namespace or shared
   * with it by the server, one of another type, one that cannot be read, or a host that cannot tell.
   * A check should then keep quiet; the server's own check reports a service that is missing or
   * wrong.
   *
   * @since 0.25
   */
  default <S extends Record> S service(String name, Class<S> type) {
    return null;
  }

  boolean outputWired(String output);

  /**
   * For a node type with a reply connector: whether any node of the flow connects to this node's
   * reply connector. Since Node API 0.6.
   */
  default boolean replyConnected() {
    return false;
  }

  /**
   * The node configs of the other nodes of a node type in this node's namespace, as JSON. For
   * checks such as "this HTTP path is already taken".
   */
  default java.util.List<tools.jackson.databind.JsonNode> otherConfigs(String nodeTypeId) {
    return java.util.List.of();
  }

  /**
   * For a node type that is {@link Served}: the {@link Member#shown} JSON of the other members of
   * the same service in the draft, across namespaces for a server service, so a type can refuse a
   * duplicate (a tool name twice) before deploy. Empty for other nodes, or a host without the
   * information. Fields of kind SECRET are removed by name, as in {@link Member#shown}. For a
   * server service they come from other namespaces too: a problem's words must not quote them (say
   * "a tool named X exists elsewhere on this service", never another member's flow or node name).
   * Since Node API 0.8.
   */
  default java.util.List<tools.jackson.databind.JsonNode> serviceMembers() {
    return java.util.List.of();
  }

  /**
   * What a store holds, as far as a draft check needs to know (since Node API 0.19). More values
   * may come in a later release: treat anything else as can't tell.
   */
  enum StoreHolds {
    /** There is no such store now (a namespace store is made when the flow is deployed). */
    MISSING,
    /** The store is there and holds no record. */
    EMPTY,
    /** The store holds at least one record. */
    RECORDS,
    /** The host cannot tell: a check should then keep quiet. */
    CANT_TELL
  }

  /**
   * What the store {@code name} holds ({@code orders} for one of this node's namespace, {@code
   * server/orders} for one of the server), for a warning such as "the store of caller keys is
   * empty: nobody is let in". Since Node API 0.19; a server before it answers {@link
   * StoreHolds#CANT_TELL}.
   */
  default StoreHolds storeHolds(String name) {
    return StoreHolds.CANT_TELL;
  }
}
