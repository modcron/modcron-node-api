// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

/** A host that has no folder for the whole server refuses in words a node can catch. */
class ServerPluginDataDefaultTest {
  @Test
  void aHostWithoutOneSaysSo() {
    InvocationHandler onlyDefaults =
        (proxy, method, args) -> {
          if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
          throw new AssertionError("not a default: " + method.getName());
        };
    for (Class<?> type : new Class<?>[] {NodeHost.class, TriggerHost.class, StreamHost.class}) {
      NodeHost<?> host =
          (NodeHost<?>)
              Proxy.newProxyInstance(
                  NodeHost.class.getClassLoader(), new Class<?>[] {type}, onlyDefaults);
      assertThatThrownBy(host::serverPluginData)
          .isInstanceOf(NodeError.class)
          .hasMessage("This server keeps no plugin data for the whole server.");
    }
  }
}
