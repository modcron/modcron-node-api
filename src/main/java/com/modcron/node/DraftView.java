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

  /** Whether a node of this type is reachable from this node, following connections. */
  boolean reachableDownstream(String nodeTypeId);

  boolean reachableUpstream(String nodeTypeId);

  /**
   * The names of the triggers upstream of this node, following connections within this flow, whose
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

  boolean variableExists(String name);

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
}
