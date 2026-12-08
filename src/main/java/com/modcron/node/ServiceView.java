// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The services a node's configuration names, read-only, for {@code connections(config, services)}
 * (since 0.3): the same records {@code host.service(name, type)} gives a running node, from
 * the configuration being deployed.
 */
@FunctionalInterface
public interface ServiceView {
  /**
   * The service of this name in the node's namespace (or the server's), as {@code
   * host.service(name, type)} would give it; null when there is none, it is of another type, or it
   * cannot be read now (the draft check reports such a config; a declaration then has no need).
   */
  <S extends Record> S service(String name, Class<S> type);

  /** No services (a node type asked outside a deploy). */
  ServiceView NONE =
      new ServiceView() {
        @Override
        public <S extends Record> S service(String name, Class<S> type) {
          return null;
        }
      };
}
