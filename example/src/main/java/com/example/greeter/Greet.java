// SPDX-License-Identifier: Apache-2.0
package com.example.greeter;

import com.modcron.node.Field;
import com.modcron.node.Message;
import com.modcron.node.NodeHost;
import com.modcron.node.NodeType;
import com.modcron.node.Outputs;
import com.modcron.node.ProcessNode;
import tools.jackson.databind.node.StringNode;

/** Puts a greeting into each message's payload at {@code greeting}. */
@NodeType(
    id = "example-greet",
    name = "Greet",
    category = "function",
    description = "Adds a greeting to the message: payload.greeting = \"Hello, <name>!\".")
public class Greet implements ProcessNode<Greet.Config> {

  /** The node's settings, as the editor shows them. */
  public record Config(
      @Field(label = "Name", defaultValue = "world", help = "Who to greet.") String name) {}

  @Override
  public Outputs onMessage(Message in, NodeHost<Config> host) {
    String name = host.config().name() == null ? "world" : host.config().name();
    return Outputs.to(
        "out",
        in.withValueAt("payload.greeting", StringNode.valueOf("Hello, " + name + "!")));
  }
}
