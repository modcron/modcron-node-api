// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.reflect.Constructor;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A plugin, the kit or a test harness compiled against Node API 0.18.0 that builds an {@link
 * HttpRequest} runs unchanged on this one: every constructor 0.18.0 had is still here with the same
 * signature, and a class compiled against the released 0.18.0 jar constructs requests on this
 * Node API without a linkage error. Since 0.19 the record has one more component ({@link
 * HttpRequest#carried()}), so only a record pattern of the old eight components no longer
 * matches.
 *
 * <p>The released jar is taken from the local Maven repository (where building any of our plugins
 * puts it); without it a plain run skips and a full run ({@code -Dfull}) fails, saying so.
 */
class HttpRequestOlderCallersTest {
  static final String RELEASED = "0.18.0";

  static Path releasedJar() {
    String repo =
        System.getProperty(
            "node-api.local-repository",
            Path.of(System.getProperty("user.home"), ".m2", "repository").toString());
    return Path.of(
        repo, "com", "modcron", "modcron-node-api", RELEASED, "modcron-node-api-" + RELEASED + ".jar");
  }

  /**
   * The released jar. Without it a plain run skips, saying so; a full run ({@code -Dfull}) fails
   * with the same words, because a skip would prove nothing there.
   */
  static Path jarOrSkip() {
    Path jar = releasedJar();
    String why =
        "Node API "
            + RELEASED
            + " is not in the local Maven repository ("
            + jar
            + "): install the released jar to run this check";
    if (Boolean.getBoolean("full")) assertThat(jar).as(why).isRegularFile();
    else assumeTrue(Files.isRegularFile(jar), why);
    return jar;
  }

  static List<String> names(Class<?>[] types) {
    return Arrays.stream(types).map(Class::getName).toList();
  }

  @Test
  void everyConstructorOfTheReleasedHttpRequestIsStillHere() throws Exception {
    Path jar = jarOrSkip();
    try (URLClassLoader released =
        new URLClassLoader(new URL[] {jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
      Class<?> old = Class.forName(HttpRequest.class.getName(), false, released);
      assertThat(old.getClassLoader()).isSameAs(released);
      List<List<String>> now =
          Arrays.stream(HttpRequest.class.getConstructors())
              .map(c -> names(c.getParameterTypes()))
              .toList();
      Constructor<?>[] then = old.getConstructors();
      assertThat(then).isNotEmpty();
      for (Constructor<?> c : then)
        assertThat(now).as("a constructor of " + RELEASED).contains(names(c.getParameterTypes()));
    }
  }

  @Test
  void aClassCompiledAgainstTheReleasedJarConstructsRequestsOnThisNodeApi(@TempDir Path dir)
      throws Exception {
    Path jar = jarOrSkip();
    Path src = dir.resolve("src/older/Caller.java");
    Files.createDirectories(src.getParent());
    Files.writeString(
        src,
        """
        package older;

        import com.modcron.node.HttpRequest;
        import java.util.List;
        import java.util.Map;

        public class Caller implements java.util.function.Supplier<List<Object>> {
          public List<Object> get() {
            byte[] body = "{}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return List.of(
                new HttpRequest("POST", "/a", Map.of(), Map.of(), "application/json", body),
                new HttpRequest(
                    "POST", "/b/x", Map.of(), Map.of(), "application/json", body, "x", "http://h/b/x"));
          }
        }
        """);
    Path classes = dir.resolve("classes");
    Files.createDirectories(classes);
    int compiled =
        ToolProvider.getSystemJavaCompiler()
            .run(
                null,
                null,
                null,
                "-classpath",
                jar.toString(),
                "-d",
                classes.toString(),
                src.toString());
    assertThat(compiled).as("compiled against " + RELEASED).isZero();
    try (URLClassLoader loader =
        new URLClassLoader(new URL[] {classes.toUri().toURL()}, HttpRequest.class.getClassLoader())) {
      @SuppressWarnings("unchecked")
      Supplier<List<Object>> caller =
          (Supplier<List<Object>>)
              Class.forName("older.Caller", true, loader).getDeclaredConstructor().newInstance();
      List<Object> made = caller.get(); // a NoSuchMethodError here would be the break
      assertThat(made).hasSize(2).allMatch(r -> r instanceof HttpRequest);
      HttpRequest b = (HttpRequest) made.get(1);
      assertThat(b.pathRest()).isEqualTo("x");
      assertThat(b.url()).isEqualTo("http://h/b/x");
      assertThat(b.carried()).isNull();
    }
  }
}
