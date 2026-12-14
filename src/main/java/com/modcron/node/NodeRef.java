// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * One item of a {@link FieldKind#NODES} field (since Node API 0.15): a node or a whole flow of the
 * node's namespace, by id. Exactly one of {@code node} and {@code flow} is set, and not blank;
 * saved as {@code {"node": id}} or {@code {"flow": id}}, the other left out.
 *
 * @param node a node's id, or null
 * @param flow a flow's id, or null
 */
public record NodeRef(String node, String flow) {
  public NodeRef {
    if (blank(node) == blank(flow))
      throw new IllegalArgumentException(
          "Each item must name either a node or a flow, by its id, not both and not neither");
  }

  private static boolean blank(String s) {
    return s == null || s.isBlank();
  }

  /** A node, by id. */
  public static NodeRef node(String id) {
    return new NodeRef(id, null);
  }

  /** A whole flow, by id. */
  public static NodeRef flow(String id) {
    return new NodeRef(null, id);
  }

  /** Whether it names a whole flow. */
  public boolean isFlow() {
    return flow != null;
  }
}
