// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The Node API's public surface, recorded with its version in {@code
 * src/test/resources/node-api-surface.txt}. A plugin built against Node API x.y runs on a server
 * with the same major and a minor not older, so, measured from the <b>last published release</b>
 * (what {@code main} carries, read with git from {@code origin/main}, as of the clone's last fetch:
 * an old one may say "no bump" after a release published one; a fresh clone judges it
 * right): an addition needs a version
 * above the published one (one minor bump per release, not one per addition), a removal or change
 * a newer major one (the project version in pom.xml); before 1.0 a removal
 * may ride a minor bump only when no released plugin of ours used it, listed in {@code
 * src/test/resources/node-api-removed-before-1.0.txt} (and named in the release notes). Members
 * added on {@code next} since the release are not yet published: taking one out again is free.
 * After any change, record the new surface by running this test with {@code
 * -Dnode-api.record=true}; the failure says whether the version must go up first.
 */
class NodeApiSurfaceTest {
  static final Path RECORD = Path.of("src/test/resources/node-api-surface.txt");

  static final Path REMOVED_BEFORE_1 = Path.of("src/test/resources/node-api-removed-before-1.0.txt");

  /** The published surface and version: from origin/main, else null. */
  record Published(String version, List<String> surface, String from) {}

  @Test
  void theSurfaceChangesOnlyWithTheVersion() throws Exception {
    String version = version();
    List<String> now = surface();
    List<String> recorded = Files.readAllLines(RECORD, StandardCharsets.UTF_8);
    String recordedVersion = recorded.getFirst().replaceFirst("^version=", "");
    List<String> was = recorded.subList(1, recorded.size());
    if (new TreeSet<>(was).equals(new TreeSet<>(now)) && version.equals(recordedVersion)) return;

    Published pub = published();
    List<String> base = pub != null && pub.surface() != null ? pub.surface() : was;
    String baseVersion = pub != null ? pub.version() : recordedVersion;
    String from =
        pub != null
            ? pub.from()
            : "this branch's own record (origin/main could not be read with git, so this is"
                + " stricter than the rule)";
    String problem = judge(base, baseVersion, now, version, allowedRemovals(), from);
    if (problem != null) fail(problem);
    if (Boolean.getBoolean("node-api.record")) {
      Files.write(
          RECORD,
          Stream.concat(Stream.of("version=" + version), now.stream()).toList(),
          StandardCharsets.UTF_8);
      return;
    }
    fail(
        "The Node API's surface or version changed since it was recorded ("
            + recordedVersion
            + "). NO version bump is needed: "
            + version
            + " is already right against the published "
            + baseVersion
            + " ("
            + from
            + "). Record it: run this test with -Dnode-api.record=true and commit"
            + " src/test/resources/node-api-surface.txt.");
  }

  /** The last published release's Node API (origin/main), or null when git cannot say. */
  static Published published() {
    String file = git("show", "origin/main:src/test/resources/node-api-surface.txt");
    if (file != null && file.startsWith("version=")) {
      List<String> lines = file.lines().toList();
      return new Published(
          lines.getFirst().substring("version=".length()).strip(),
          lines.subList(1, lines.size()),
          "origin/main's node-api-surface.txt, as of your last fetch");
    }
    String pom = git("show", "origin/main:pom.xml");
    if (pom == null) return null;
    var own = java.util.regex.Pattern.compile("<modcron.node-api.version>([^<]+)<").matcher(pom);
    if (own.find())
      return new Published(own.group(1).strip(), null, "origin/main's pom, as of your last fetch");
    // before the Node API had its own number it was the project's version
    var project =
        java.util.regex.Pattern.compile("<artifactId>modcron-parent</artifactId>\\s*<version>([^<]+)<")
            .matcher(pom);
    return project.find()
        ? new Published(
            project.group(1).strip(), null, "origin/main's pom (project version), as of your last fetch")
        : null;
  }

  /** What git prints for these arguments, or null when it fails or takes over 10 s. */
  static String git(String... args) {
    Path out = null;
    try {
      out = Files.createTempFile("node-api-git", ".txt");
      var cmd = new ArrayList<String>(List.of("git"));
      cmd.addAll(List.of(args));
      Process p =
          new ProcessBuilder(cmd)
              .redirectError(ProcessBuilder.Redirect.DISCARD)
              .redirectOutput(out.toFile())
              .start();
      p.getOutputStream().close();
      if (!p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
        p.destroyForcibly();
        return null;
      }
      return p.exitValue() == 0 ? Files.readString(out, StandardCharsets.UTF_8) : null;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return null;
    } catch (IOException e) {
      return null;
    } finally {
      if (out != null)
        try {
          Files.deleteIfExists(out);
        } catch (IOException ignored) {
          // a temp file
        }
    }
  }


  /**
   * The removals allowed on a minor bump before 1.0: lines "&lt;version&gt; | &lt;surface line&gt; |
   * why", each naming the version that removed it (one no released plugin of ours used; the
   * release notes name it).
   */
  static java.util.Set<String> allowedRemovals() throws IOException {
    var out = new java.util.HashSet<String>();
    if (!Files.exists(REMOVED_BEFORE_1)) return out;
    for (String line : Files.readAllLines(REMOVED_BEFORE_1, StandardCharsets.UTF_8)) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] p = line.split("\\s*\\|\\s*");
      out.add(p[0].strip() + " " + p[1].strip());
    }
    return out;
  }

  /**
   * Null when going from the published surface and version to these is allowed, else what to do:
   * an addition needs a version above the published one in minor (or major); a removal or change
   * a newer major, except before 1.0, where a newer minor will do for a removal listed for that
   * version in {@code node-api-removed-before-1.0.txt}.
   */
  static String judge(
      List<String> was,
      String wasVersion,
      List<String> now,
      String nowVersion,
      java.util.Set<String> allowed,
      String from) {
    var added = new TreeSet<>(now);
    was.forEach(added::remove);
    var removed = new TreeSet<>(was);
    now.forEach(removed::remove);
    if (added.isEmpty() && removed.isEmpty()) return null;
    int[] v = parts(nowVersion), r = parts(wasVersion);
    boolean major = v[0] > r[0];
    boolean minor = v[0] == r[0] && v[1] > r[1];
    String diff =
        (added.isEmpty() ? "" : "\nadded since it:\n  " + String.join("\n  ", added))
            + (removed.isEmpty()
                ? ""
                : "\nremoved or changed since it:\n  " + String.join("\n  ", removed));
    String nextMinor = r[0] + "." + (r[1] + 1) + ".0", nextMajor = (r[0] + 1) + ".0.0";
    String published = " the published Node API is " + wasVersion + " (" + from + ")";
    if (removed.isEmpty()) {
      return major || minor
          ? null
          : "BUMP THE VERSION: the Node API gained members since the last published release, and"
              + published
              + ", which this branch still says ("
              + nowVersion
              + "). Set modcron.node-api.version in the parent pom to "
              + nextMinor
              + " (one bump per release: later additions before the next release need none),"
              + " then run this test with -Dnode-api.record=true."
              + diff;
    }
    if (major) return null;
    var unlisted = new TreeSet<String>();
    for (String line : removed)
      if (!(v[0] == 0 && minor && allowed.contains(nowVersion + " " + line))) unlisted.add(line);
    if (unlisted.isEmpty()) return null;
    return "BUMP THE MAJOR VERSION: members published in the last release were removed or changed,"
        + " and"
        + published
        + " (this branch: "
        + nowVersion
        + "). That needs "
        + nextMajor
        + ". Before 1.0 a minor above the published one ("
        + (minor ? nowVersion : nextMinor)
        + ") will do only for a removal no released plugin of ours used, listed for that version in "
        + REMOVED_BEFORE_1
        + " (and named in the release notes); from 1.0 a removal is always a major. Then run this"
        + " test with -Dnode-api.record=true."
        + "\nnot allowed:\n  "
        + String.join("\n  ", unlisted)
        + diff;
  }

  @Test
  void theRuleOfTheVersions() {
    List<String> pub = List.of("a", "b");
    java.util.Set<String> none = java.util.Set.of();
    String f = "test";
    assertThat(judge(pub, "0.4.0", pub, "0.4.0", none, f)).isNull();
    // an addition: above the published version, once per release
    assertThat(judge(pub, "0.4.0", List.of("a", "b", "c"), "0.4.0", none, f))
        .contains("BUMP THE VERSION")
        .contains("to 0.5.0");
    assertThat(judge(pub, "0.4.0", List.of("a", "b", "c"), "0.5.0", none, f)).isNull();
    assertThat(judge(pub, "0.4.0", List.of("a", "b", "c", "d"), "0.5.0", none, f))
        .as("a second addition before the release needs no second bump")
        .isNull();
    assertThat(judge(pub, "0.4.0", List.of("a", "b", "c"), "0.4.1", none, f))
        .contains("BUMP THE VERSION");
    // something added on next since the release and taken out again is free
    assertThat(judge(pub, "0.4.0", List.of("a", "b"), "0.5.0", none, f)).isNull();
    // a removal of a published member: a major, or before 1.0 a minor with the line listed
    assertThat(judge(pub, "0.4.0", List.of("a"), "0.5.0", none, f))
        .contains("BUMP THE MAJOR VERSION")
        .contains("not allowed:\n  b");
    assertThat(judge(pub, "0.4.0", List.of("a"), "0.5.0", java.util.Set.of("0.5.0 b"), f)).isNull();
    assertThat(judge(pub, "0.4.0", List.of("a"), "0.6.0", java.util.Set.of("0.5.0 b"), f))
        .contains("not allowed");
    assertThat(judge(pub, "0.4.0", List.of("a"), "0.4.0", java.util.Set.of("0.4.0 b"), f))
        .contains("not allowed");
    assertThat(judge(pub, "0.4.0", List.of("a"), "1.0.0", none, f)).isNull();
    assertThat(judge(pub, "1.2.0", List.of("a"), "1.3.0", java.util.Set.of("1.3.0 b"), f))
        .contains("from 1.0 a removal is always a major");
  }

  static int[] parts(String v) {
    String[] p = v.split("[.-]");
    return new int[] {Integer.parseInt(p[0]), Integer.parseInt(p[1])};
  }

  static String version() throws IOException {
    Properties p = new Properties();
    try (InputStream in = NodeType.class.getResourceAsStream("/META-INF/modcron/node-api.properties")) {
      p.load(in);
    }
    return p.getProperty("version").strip();
  }

  /**
   * One sorted line per public class and per public or protected member of the contract: every
   * class under {@code com.modcron.node} and all its subpackages (a new subpackage is in at once),
   * except {@code com.modcron.node.internal}, which is not part of the contract. Members carry
   * their generic signatures, {@code throws} clauses and, for annotation elements, their default
   * values (a changed default changes what built plugins mean, so it counts as a change).
   */
  static List<String> surface() throws Exception {
    Path root = Path.of(NodeType.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    List<String> names;
    try (Stream<Path> s = Files.walk(root)) {
      names =
          s.map(p -> root.relativize(p).toString().replace('\\', '/'))
              .filter(n -> n.endsWith(".class") && !n.endsWith("package-info.class"))
              .filter(n -> n.startsWith("com/modcron/node/"))
              .filter(n -> !n.startsWith("com/modcron/node/internal/"))
              .map(n -> n.substring(0, n.length() - 6).replace('/', '.'))
              .toList();
    }
    var lines = new TreeSet<String>();
    for (String name : names) {
      Class<?> c = Class.forName(name, false, NodeType.class.getClassLoader());
      if (!visible(c)) continue;
      String cn = c.getName();
      lines.add(cn + " " + kind(c) + (c.getTypeParameters().length > 0 ? " " + typeParams(c.getTypeParameters()).strip() : "") + supers(c));
      for (Field f : c.getDeclaredFields())
        if (member(f.getModifiers()) && !f.isSynthetic())
          lines.add(cn + " field " + mods(f.getModifiers()) + type(f.getGenericType()) + " " + f.getName());
      for (Constructor<?> k : c.getDeclaredConstructors())
        if (member(k.getModifiers()) && !k.isSynthetic())
          lines.add(cn + " new(" + params(k.getGenericParameterTypes()) + ")" + throwsOf(k.getGenericExceptionTypes()));
      for (Method m : c.getDeclaredMethods())
        if (member(m.getModifiers()) && !m.isSynthetic() && !m.isBridge())
          lines.add(
              cn
                  + " method "
                  + mods(m.getModifiers() & ~Modifier.ABSTRACT)
                  + (m.isDefault() ? "default " : "")
                  + typeParams(m.getTypeParameters())
                  + type(m.getGenericReturnType())
                  + " "
                  + m.getName()
                  + "("
                  + params(m.getGenericParameterTypes())
                  + ")"
                  + throwsOf(m.getGenericExceptionTypes())
                  + (m.getDefaultValue() != null ? " default " + deflt(m.getDefaultValue()) : ""));
    }
    return new ArrayList<>(lines);
  }

  static boolean visible(Class<?> c) {
    for (Class<?> k = c; k != null; k = k.getEnclosingClass()) {
      if (k.isAnonymousClass() || k.isLocalClass() || k.isSynthetic()) return false;
      int m = k.getModifiers();
      boolean nested = k.getEnclosingClass() != null;
      if (!Modifier.isPublic(m) && !(nested && Modifier.isProtected(m))) return false;
    }
    return true;
  }

  static boolean member(int m) {
    return Modifier.isPublic(m) || Modifier.isProtected(m);
  }

  static String kind(Class<?> c) {
    if (c.isAnnotation()) return "annotation";
    if (c.isEnum()) return "enum";
    if (c.isRecord())
      return "record("
          + Arrays.stream(c.getRecordComponents())
              .map(rc -> type(rc.getGenericType()) + " " + rc.getName())
              .collect(Collectors.joining(", "))
          + ")";
    if (c.isInterface()) return (c.isSealed() ? "sealed " : "") + "interface";
    int m = c.getModifiers();
    return (Modifier.isAbstract(m) ? "abstract " : "")
        + (Modifier.isFinal(m) ? "final " : "")
        + (c.isSealed() ? "sealed " : "")
        + "class";
  }

  static String supers(Class<?> c) {
    var parts = new ArrayList<String>();
    Type s = c.getGenericSuperclass();
    if (s != null && s != Object.class && !c.isEnum() && !c.isRecord())
      parts.add("extends " + type(s));
    for (Type i : c.getGenericInterfaces())
      if (!c.isAnnotation()) parts.add("implements " + type(i));
    if (c.isSealed())
      parts.add(
          "permits "
              + Arrays.stream(c.getPermittedSubclasses()).map(Class::getName).sorted().collect(Collectors.joining(",")));
    return parts.isEmpty() ? "" : " " + String.join(" ", parts);
  }

  static String mods(int m) {
    return (Modifier.isProtected(m) ? "protected " : "")
        + (Modifier.isStatic(m) ? "static " : "")
        + (Modifier.isFinal(m) ? "final " : "");
  }

  static String params(Type[] types) {
    return Arrays.stream(types).map(NodeApiSurfaceTest::type).collect(Collectors.joining(", "));
  }

  static String throwsOf(Type[] types) {
    return types.length == 0 ? "" : " throws " + params(types);
  }

  static String typeParams(java.lang.reflect.TypeVariable<?>[] vars) {
    if (vars.length == 0) return "";
    return "<"
        + Arrays.stream(vars)
            .map(v -> v.getName() + " extends " + params(v.getBounds()).replace(", ", " & "))
            .collect(Collectors.joining(", "))
        + "> ";
  }

  static String type(Type t) {
    return t.getTypeName();
  }

  static String deflt(Object v) {
    if (v.getClass().isArray()) {
      int n = java.lang.reflect.Array.getLength(v);
      var out = new ArrayList<String>();
      for (int i = 0; i < n; i++) out.add(deflt(java.lang.reflect.Array.get(v, i)));
      return "{" + String.join(",", out) + "}";
    }
    if (v instanceof Class<?> k) return k.getName() + ".class";
    if (v instanceof String t) return '"' + t + '"';
    if (v instanceof Character c) return "'" + c + "'";
    if (v instanceof Enum<?> e) return e.getDeclaringClass().getName() + "." + e.name();
    if (v instanceof AnnotatedElement) return v.toString();
    return String.valueOf(v);
  }
}
