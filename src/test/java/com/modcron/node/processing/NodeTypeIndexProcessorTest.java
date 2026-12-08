// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.processing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NodeTypeIndexProcessorTest {

  @Test
  void writesTheIndex(@TempDir Path dir) throws Exception {
    Path src = dir.resolve("src/demo");
    Files.createDirectories(src);
    Files.writeString(
        src.resolve("Hello.java"),
        """
        package demo;
        import com.modcron.node.*;
        @NodeType(id = "hello", name = "Hello")
        public class Hello implements ProcessNode<NoConfig> {
          public Outputs onMessage(Message in, NodeHost<NoConfig> host) { return Outputs.to("out", in); }
          @NodeType(id = "inner", name = "Inner")
          public static class Inner implements ProcessNode<NoConfig> {
            public Outputs onMessage(Message in, NodeHost<NoConfig> host) { return Outputs.none(); }
          }
        }
        """);
    Path out = dir.resolve("out");
    Files.createDirectories(out);
    JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
    int rc =
        javac.run(
            null,
            null,
            null,
            "-proc:full",
            "-processor",
            NodeTypeIndexProcessor.class.getName(),
            "-cp",
            System.getProperty("java.class.path"),
            "-d",
            out.toString(),
            src.resolve("Hello.java").toString());
    assertThat(rc).isZero();
    List<String> lines =
        Files.readAllLines(
            out.resolve(NodeTypeIndexProcessor.INDEX.replace('/', File.separatorChar)));
    assertThat(lines).containsExactly("demo.Hello", "demo.Hello$Inner");
    // and the Node API version it was compiled against: this Node API's own
    var props = new java.util.Properties();
    try (var in = NodeTypeIndexProcessor.class.getResourceAsStream("/META-INF/modcron/node-api.properties")) {
      props.load(in);
    }
    assertThat(props.getProperty("version")).matches("\\d+\\.\\d+\\.\\d+.*");
    // only the Node API's own: Modcron's version is the engine's to say (its modcron.properties)
    assertThat(props.getProperty("modcron")).isNull();
    assertThat(
            Files.readString(
                    out.resolve(NodeTypeIndexProcessor.BUILT_FOR.replace('/', File.separatorChar)))
                .strip())
        .isEqualTo(props.getProperty("version"));
  }
}
