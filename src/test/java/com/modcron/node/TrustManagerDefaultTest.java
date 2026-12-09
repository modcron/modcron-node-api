// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

/** A host older than Node API 0.8 gives no trust manager, and says so. */
class TrustManagerDefaultTest {
  @Test
  void anOlderHostSaysItCannot() {
    InvocationHandler onlyDefaults =
        (proxy, method, args) -> {
          if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
          throw new AssertionError("not a default: " + method.getName());
        };
    NodeHost<?> host =
        (NodeHost<?>)
            Proxy.newProxyInstance(
                NodeHost.class.getClassLoader(), new Class<?>[] {NodeHost.class}, onlyDefaults);
    for (TlsTrust trust : TlsTrust.values())
      assertThatThrownBy(() -> host.trustManager(trust))
          .isInstanceOf(UnsupportedOperationException.class)
          .hasMessage("This host gives no trust manager");
  }
}
