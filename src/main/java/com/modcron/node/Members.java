// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;

/**
 * An immutable snapshot of a service's members: the deployed nodes whose type is {@link Served} and
 * whose service field finds the service (and, for a type with a link, its processing nodes: {@link
 * #processing}). Nothing in it is alive: a {@link Member} is a handle by node id and generation,
 * never a reference to the running node. Since Node API 0.8.
 */
public interface Members {

  /**
   * Moves on every change: members deployed, removed or their shown fields changed, disabled,
   * enabled, reset, or their plugin replaced. An equal generation is the same list.
   */
  long generation();

  /**
   * In a stable order (namespace, flow, node name, then node id); disabled members included,
   * flagged.
   */
  List<Member> all();

  /**
   * The other nodes that name the service, in the same order (since Node API 0.10): processing
   * nodes, and triggers whose type is not {@link Served}. Listed for a service whose type has a
   * {@link ServiceType#link}, empty otherwise. They take no requests ({@link Member#serve} refuses);
   * they reach the running instance with {@link NodeHost#serviceInstance}.
   */
  default List<Member> processing() {
    return List.of();
  }
}
