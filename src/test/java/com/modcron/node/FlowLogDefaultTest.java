// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.modcron.node.flowlog.FlowLogRefused;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

/** A host of a server from before logs refuses in words a node can catch, and tells the kind. */
class FlowLogDefaultTest {
  @Test
  void aHostWithoutLogsSaysSo() {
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
      FlowLogRefused refused =
          catchThrowableOfType(FlowLogRefused.class, () -> host.flowLog("signups"));
      assertThat(refused).hasMessage("This server has no logs for flows");
      assertThat(refused.reason()).isEqualTo(FlowLogRefused.Reason.UNAVAILABLE);
      assertThat(refused).isInstanceOf(NodeError.class);
    }
  }
}
