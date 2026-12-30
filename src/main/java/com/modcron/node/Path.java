// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * A path: the one way of writing where a value sits in a message, in the style of {@code
 * payload.customer.id}. See {@code docs/paths.md}.
 *
 * <p>Reading a path that does not exist gives null. Writing is allowed under {@code payload}, and
 * to {@code tags} and {@code priority} as a whole.
 */
public final class Path {

  /**
   * The root of the namespace variables: {@code vars.baseUrl} reads the namespace variable {@code
   * baseUrl} of the namespace of the node handling the message (see {@link
   * Message#namespaceVariables}). Read-only. Since 0.18.
   */
  public static final String VARIABLES = "vars";

  /**
   * The root of the secrets: {@code secrets.anthropic} (or {@code secrets["my key"]}) reads the
   * secret the node handling the message may use under that name (its namespace's, else a server
   * secret shared with it; see {@link Message#secretValue}), as text. Nothing comes after the name,
   * and {@code secrets} alone is not a path. Read-only. A secret that does not exist is an error
   * ({@link SecretMissing}), never an empty value. Since 0.19.
   */
  public static final String SECRETS = "secrets";

  /** The roots a path may start with. */
  public static final Set<String> ROOTS =
      Set.of(
          VARIABLES,
          SECRETS,
          "payload",
          "tags",
          "priority",
          "attachments",
          "error",
          "history",
          "id",
          "traceId",
          "parentId");

  /** The words for a write to a {@code vars} path. Since 0.18. */
  public static final String READ_ONLY =
      "A variable cannot be changed by a flow: change it in Settings › Variables.";

  /** The words for a write to a {@code secrets} path. Since 0.19. */
  public static final String SECRET_READ_ONLY =
      "A secret cannot be changed by a flow: change it in Settings › Secrets.";

  private static final JsonNodeFactory JSON = JsonNodeFactory.instance;

  /** One step after the root. */
  public sealed interface Segment permits Name, Index, HistoryByName, HistoryByType {}

  /** A field of an object. */
  public record Name(String name) implements Segment {}

  /** An array position; negative only on history (counting back from this node). */
  public record Index(int index) implements Segment {}

  /** {@code history["Fetch customer"]}: the most recent hop through a node with that name. */
  public record HistoryByName(String nodeName) implements Segment {}

  /** {@code history[type:http-in]}: the most recent hop through a node of that node type. */
  public record HistoryByType(String nodeTypeId) implements Segment {}

  private final String text;
  private final String root;
  private final List<Segment> segments;

  private Path(String text, String root, List<Segment> segments) {
    this.text = text;
    this.root = root;
    this.segments = List.copyOf(segments);
  }

  public String root() {
    return root;
  }

  public List<Segment> segments() {
    return segments;
  }

  /** Whether this path reads a secret ({@code secrets.name}). Since 0.19. */
  public boolean isSecret() {
    return root.equals(SECRETS);
  }

  /** The secret this path reads ({@code anthropic} for {@code secrets.anthropic}), or null. Since 0.19. */
  public String secretName() {
    return isSecret() && segments.getFirst() instanceof Name n ? n.name() : null;
  }

  /** The readable form of a secret, shown wherever its value must not be: {@code ‹secret name›}. Since 0.19. */
  public static String shownSecret(String name) {
    return "\u2039secret " + name + "\u203a";
  }

  /** Whether this path reads the namespace variables ({@code vars...}). Since 0.18. */
  public boolean isVariables() {
    return root.equals(VARIABLES);
  }

  /**
   * The namespace variable this path reads ({@code baseUrl} for {@code vars.baseUrl.x} or {@code
   * vars["baseUrl"]}), or null if it reads none or all of them. Since 0.18.
   */
  public String variableName() {
    return isVariables() && !segments.isEmpty() && segments.getFirst() instanceof Name n
        ? n.name()
        : null;
  }

  @Override
  public String toString() {
    return text;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Path p && p.text.equals(text);
  }

  @Override
  public int hashCode() {
    return text.hashCode();
  }

  /**
   * Parses a path.
   *
   * @throws IllegalArgumentException if it is not a valid path; the message says why
   */
  public static Path parse(String text) {
    Objects.requireNonNull(text, "path");
    String s = text.strip();
    int[] pos = {0};
    String root = readName(s, pos);
    if (root == null) {
      throw new IllegalArgumentException("A path starts with one of " + sortedRoots() + ": " + s);
    }
    if (!ROOTS.contains(root)) {
      throw new IllegalArgumentException(
          "Unknown path root '" + root + "'; expected one of " + sortedRoots());
    }
    List<Segment> segments = new ArrayList<>();
    boolean history = root.equals("history");
    boolean first = true;
    while (pos[0] < s.length()) {
      char c = s.charAt(pos[0]);
      if (c == '.') {
        pos[0]++;
        String name = readName(s, pos);
        if (name == null) {
          throw new IllegalArgumentException("Expected a name after '.' at " + pos[0] + ": " + s);
        }
        segments.add(new Name(name));
      } else if (c == '[') {
        pos[0]++;
        segments.add(readBracket(s, pos, history && first));
        if (pos[0] >= s.length() || s.charAt(pos[0]) != ']') {
          throw new IllegalArgumentException("Expected ']' at " + pos[0] + ": " + s);
        }
        pos[0]++;
      } else {
        throw new IllegalArgumentException("Unexpected '" + c + "' at " + pos[0] + ": " + s);
      }
      first = false;
    }
    if (root.equals(SECRETS)) {
      if (segments.isEmpty()) {
        throw new IllegalArgumentException("Name the secret: secrets.name, for example secrets.gh.");
      }
      if (segments.size() > 1 || !(segments.getFirst() instanceof Name)) {
        throw new IllegalArgumentException("A secret is text: nothing comes after its name: " + s);
      }
    }
    return new Path(s, root, segments);
  }

  /** True if the text is a valid path. */
  public static boolean isValid(String text) {
    try {
      parse(text);
      return true;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private static String sortedRoots() {
    return ROOTS.stream().sorted().toList().toString();
  }

  private static String readName(String s, int[] pos) {
    int start = pos[0];
    if (start >= s.length()) {
      return null;
    }
    char c = s.charAt(start);
    if (!(Character.isLetter(c) || c == '_')) {
      return null;
    }
    int i = start + 1;
    while (i < s.length()) {
      char d = s.charAt(i);
      if (Character.isLetterOrDigit(d) || d == '_' || d == '-') {
        i++;
      } else {
        break;
      }
    }
    pos[0] = i;
    return s.substring(start, i);
  }

  private static Segment readBracket(String s, int[] pos, boolean historySelector) {
    if (pos[0] >= s.length()) {
      throw new IllegalArgumentException("Unclosed '[': " + s);
    }
    char c = s.charAt(pos[0]);
    if (c == '"') {
      String quoted = readQuoted(s, pos);
      return historySelector ? new HistoryByName(quoted) : new Name(quoted);
    }
    if (s.startsWith("type:", pos[0])) {
      if (!historySelector) {
        throw new IllegalArgumentException("'type:' selects from history only: " + s);
      }
      int start = pos[0] + 5;
      int end = s.indexOf(']', start);
      if (end < 0 || end == start) {
        throw new IllegalArgumentException("Expected a node type id after 'type:': " + s);
      }
      pos[0] = end;
      return new HistoryByType(s.substring(start, end).strip());
    }
    int start = pos[0];
    int i = start;
    if (i < s.length() && s.charAt(i) == '-') {
      i++;
    }
    while (i < s.length() && Character.isDigit(s.charAt(i))) {
      i++;
    }
    String number = s.substring(start, i);
    if (number.isEmpty() || number.equals("-")) {
      throw new IllegalArgumentException("Expected an index, a quoted name or type:... : " + s);
    }
    int index;
    try {
      index = Integer.parseInt(number);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Index out of range: " + number);
    }
    if (index < 0 && !historySelector) {
      throw new IllegalArgumentException("Negative indexes are allowed on history only: " + s);
    }
    pos[0] = i;
    return new Index(index);
  }

  private static String readQuoted(String s, int[] pos) {
    StringBuilder b = new StringBuilder();
    int i = pos[0] + 1;
    while (i < s.length()) {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length()) {
        b.append(s.charAt(i + 1));
        i += 2;
      } else if (c == '"') {
        pos[0] = i + 1;
        return b.toString();
      } else {
        b.append(c);
        i++;
      }
    }
    throw new IllegalArgumentException("Unclosed quote: " + s);
  }

  // ---------------------------------------------------------------- reading

  /** The value at this path in a message, or null if absent. */
  public JsonNode read(Message message) {
    JsonNode start;
    List<Segment> rest = segments;
    switch (root) {
      case "payload" -> start = message.payload();
      case "tags" -> start = tagsNode(message.tags());
      case "priority" -> start = JSON.numberNode(message.priority());
      case "id" -> start = textOrNull(message.id());
      case "traceId" -> start = textOrNull(message.traceId());
      case "parentId" -> start = textOrNull(message.parentId());
      case VARIABLES -> {
        start = message.namespaceVariables();
        String name = variableName();
        if (name != null && (start == null || !start.has(name))) {
          message.namespaceVariableMissing(name);
          return null;
        }
      }
      case SECRETS -> {
        String name = secretName();
        String value = message.secretValue(name);
        if (value == null) {
          throw new SecretMissing(name);
        }
        return JSON.stringNode(value);
      }
      case "attachments" -> start = attachmentsNode(message.attachments());
      case "error" -> start = errorNode(message.error());
      case "history" -> {
        if (segments.isEmpty()) {
          ArrayNode all = JSON.arrayNode();
          for (Hop h : message.history()) {
            all.add(hopNode(h));
          }
          return all;
        }
        Hop hop = selectHop(message, segments.getFirst());
        if (hop == null) {
          return null;
        }
        rest = segments.subList(1, segments.size());
        // reading a payload the history no longer keeps is an error in words, never a null
        if (hop.payloadNotKept() != null
            && !rest.isEmpty()
            && rest.getFirst() instanceof Name n
            && n.name().equals("payload")) {
          throw new PayloadNotKept(hop, "the path " + this);
        }
        start = hopNode(hop);
      }
      default -> throw new IllegalStateException(root);
    }
    return navigate(start, rest);
  }

  /** Follows segments from a JSON value; null if any step is absent. */
  public static JsonNode navigate(JsonNode start, List<Segment> segments) {
    JsonNode node = start;
    for (Segment seg : segments) {
      if (node == null || node.isNull() || node.isMissingNode()) {
        return null;
      }
      switch (seg) {
        case Name n -> node = node.isObject() ? node.get(n.name()) : null;
        case Index i -> node = node.isArray() && i.index() >= 0 ? node.get(i.index()) : null;
        default -> node = null;
      }
    }
    return node == null || node.isMissingNode() ? null : node;
  }

  private static Hop selectHop(Message message, Segment selector) {
    List<Hop> history = message.history();
    return switch (selector) {
      case Index i when i.index() < 0 -> message.previous(-i.index());
      case Index i -> i.index() < history.size() ? history.get(i.index()) : null;
      case HistoryByName n -> message.previousByName(n.nodeName());
      case HistoryByType t -> message.previousByType(t.nodeTypeId());
      case Name n -> null;
    };
  }

  private static JsonNode textOrNull(String s) {
    return s == null ? null : JSON.stringNode(s);
  }

  private static ArrayNode tagsNode(Set<String> tags) {
    ArrayNode a = JSON.arrayNode();
    for (String t : tags) {
      a.add(t);
    }
    return a;
  }

  private static ObjectNode attachmentsNode(Map<String, Attachment> attachments) {
    ObjectNode o = JSON.objectNode();
    for (Attachment a : attachments.values()) {
      ObjectNode meta = JSON.objectNode();
      meta.put("name", a.name());
      meta.put("contentType", a.contentType());
      meta.put("size", a.size());
      meta.put("checksum", a.checksum());
      if (!a.kept()) {
        // removed by a later node: listed, its data not kept (said, not thrown)
        meta.put("kept", false);
        meta.put("removedBy", a.removedBy());
        if (a.replaced()) meta.put("replaced", true);
      }
      o.set(a.name(), meta);
    }
    return o;
  }

  private static JsonNode errorNode(ErrorRecord e) {
    if (e == null) {
      return null;
    }
    ObjectNode o = JSON.objectNode();
    o.put("nodeId", e.nodeId());
    o.put("nodeName", e.nodeName());
    o.put("what", e.what());
    o.put("crash", e.crash());
    o.put("at", e.at() == null ? null : e.at().toString());
    if (e.details() != null) {
      o.set("details", e.details());
    }
    return o;
  }

  private static ObjectNode hopNode(Hop h) {
    ObjectNode o = JSON.objectNode();
    o.put("nodeId", h.nodeId());
    o.put("nodeName", h.nodeName());
    o.put("nodeTypeId", h.nodeTypeId());
    o.put("output", h.output());
    o.put("at", h.at() == null ? null : h.at().toString());
    if (h.payloadNotKept() == null) o.set("payload", h.payloadIfKept());
    else {
      ObjectNode nk = JSON.objectNode();
      nk.put("reason", h.payloadNotKept().reason());
      nk.put("bytes", h.payloadNotKept().bytes());
      o.set("payloadNotKept", nk); // the whole history listed: said, not thrown
    }
    o.set("tags", tagsNode(h.tags() == null ? Set.of() : h.tags()));
    o.put("priority", h.priority());
    o.set("attachments", attachmentsNode(h.attachments() == null ? Map.of() : h.attachments()));
    return o;
  }

  // ---------------------------------------------------------------- writing

  /**
   * Writes a value at this path and returns the new message. Missing objects on the way are
   * created. A null value removes the field.
   *
   * @throws IllegalArgumentException if the path is not writable or the value does not fit
   */
  public Message write(Message message, JsonNode value) {
    switch (root) {
      case "payload" -> {
        return message.withPayload(writeInto(message.payload(), segments, value));
      }
      case "tags" -> {
        if (!segments.isEmpty()) {
          throw new IllegalArgumentException("Tags are written as a whole: " + text);
        }
        Set<String> tags = new LinkedHashSet<>();
        if (value != null && !value.isNull()) {
          if (!value.isArray()) {
            throw new IllegalArgumentException("Tags must be an array of strings");
          }
          for (JsonNode t : value) {
            tags.add(t.asString());
          }
        }
        return message.withTags(tags);
      }
      case "priority" -> {
        if (!segments.isEmpty()) {
          throw new IllegalArgumentException("Priority is written as a whole: " + text);
        }
        if (value == null || !value.isIntegralNumber()) {
          throw new IllegalArgumentException("Priority must be a whole number from 0 to 9");
        }
        return message.withPriority(value.asInt());
      }
      case VARIABLES ->
          throw new IllegalArgumentException(
              "A variable cannot be changed by a flow ("
                  + text
                  + "): change it in Settings › Variables.");
      case SECRETS -> throw new IllegalArgumentException(SECRET_READ_ONLY);
      default ->
          throw new IllegalArgumentException(
              "Only payload, tags and priority can be written, not " + root);
    }
  }

  /**
   * Returns a copy of {@code root} with a value written at the segments. Only the containers along
   * the path are copied; everything else is shared.
   */
  public static JsonNode writeInto(JsonNode root, List<Segment> segments, JsonNode value) {
    if (segments.isEmpty()) {
      return value == null ? JSON.nullNode() : value;
    }
    Segment seg = segments.getFirst();
    List<Segment> rest = segments.subList(1, segments.size());
    switch (seg) {
      case Name n -> {
        ObjectNode copy = JSON.objectNode();
        if (root != null && root.isObject()) {
          copy.setAll((ObjectNode) root);
        } else if (root != null && !root.isNull() && !root.isMissingNode()) {
          throw new IllegalArgumentException("Cannot set field '" + n.name() + "' on a non-object");
        }
        if (rest.isEmpty() && value == null) {
          copy.remove(n.name());
        } else {
          copy.set(n.name(), writeInto(copy.get(n.name()), rest, value));
        }
        return copy;
      }
      case Index i -> {
        ArrayNode copy = JSON.arrayNode();
        if (root != null && root.isArray()) {
          copy.addAll((ArrayNode) root);
        } else if (root != null && !root.isNull() && !root.isMissingNode()) {
          throw new IllegalArgumentException("Cannot index into a non-array");
        }
        int idx = i.index();
        if (idx < 0 || idx > copy.size()) {
          throw new IllegalArgumentException(
              "Index " + idx + " is past the end of an array of " + copy.size());
        }
        JsonNode inner = writeInto(idx < copy.size() ? copy.get(idx) : null, rest, value);
        if (idx == copy.size()) {
          copy.add(inner);
        } else {
          copy.set(idx, inner);
        }
        return copy;
      }
      default -> throw new IllegalArgumentException("History cannot be written");
    }
  }

  // ---------------------------------------------------------------- templates

  /**
   * Replaces each {@code {{path}}} in a text with the value at that path: strings as they are,
   * other values as JSON, absent values (a missing path or a JSON null) as nothing. {@code
   * {{{path}}}} means the same as {@code {{path}}} here; it matters only in {@link #renderUrl}.
   * {@code \{{} means {@code {{} itself. A {@code }} that closes nothing is ordinary text.
   *
   * <p><b>{@code {{json path}}}</b> (since 0.9) always inserts JSON: a string quoted and escaped,
   * other values as JSON, absent values as {@code null}; so {@code {"v": {{json payload.text}}}}
   * stays valid JSON whatever the text holds. The word {@code json} and a space (or more) come
   * first; {@code {{json}}} or {@code {{json.x}}} are paths (and invalid ones: there is no root
   * {@code json}). It works in every template, {@code {{{json path}}}} too, and in URL fields the
   * JSON text is then encoded like any value.
   *
   * @throws IllegalArgumentException if a path in the text is invalid or a placeholder is not
   *     closed
   */
  public static String render(String template, Message message) {
    return render(template, message, false);
  }

  /**
   * As {@link #render}, for showing what was rendered (a node's own words, its log, its report of
   * what it sent): each secret placeholder gives the readable form {@link #shownSecret} instead of
   * the value, which is never read. Everything else renders as in {@link #render}. Since 0.19.
   */
  public static String renderShown(String template, Message message) {
    return render(template, message, true);
  }

  /**
   * As {@link #render}, for a setting that names a file or a folder: a value from the message may name
   * something in the place the setting names, not lead out of it. Since 0.25.
   *
   * <p><b>Refused:</b> a value from the message that brings a {@code ..} into the path, as a whole part
   * of it between separators ({@code /} or {@code \}), also one put together from the value and the
   * text around it. White space around the whole path does not hide one, and neither does the name of
   * a file area: in {@code files:../x} the first part is {@code ..}. Refused too: a path that is
   * empty, or only white space, once it is filled in.
   *
   * <p><b>Not refused, and the node's to look at:</b>
   *
   * <ul>
   *   <li>a value that starts with a drive or a host after other text ({@code files:out/{{payload.name}}}
   *       with {@code C:/a} or {@code //host/a}). In a file area it stays inside, as plain parts of the
   *       path. Another system may read it as another place: a node whose path goes to one (SFTP, FTP,
   *       a drive) checks that itself;
   *   <li>a last part that is empty or {@code .} because of a value: {@code files:out/{{payload.name}}}
   *       then names the folder;
   *   <li>a part that another system may read as {@code ..}, such as {@code ...}, or dots with a
   *       space after them, on Windows: for the same nodes to check;
   *   <li>any other path when the template begins with the value ({@code /etc/x}): the message
   *       then decides the whole path. A node's draft check can warn of that ({@link
   *       DraftView#outsideInputTriggersUpstream}).
   * </ul>
   *
   * <p>A {@code ..} in the template itself stays, and so does one from {@code {{vars.x}}} or {@code
   * {{secrets.x}}}: the author and the operator may write what they like.
   *
   * @throws IllegalArgumentException as {@link #render}, or for a value refused; the words name the
   *     placeholder, and the node adds the name of its field
   */
  public static String renderFilePath(String template, Message message) {
    List<Filled> pieces = filled(template == null ? "" : template, message);
    StringBuilder all = new StringBuilder();
    for (Filled p : pieces) all.append(p.text());
    String path = all.toString().strip();
    if (path.isEmpty()) {
      throw new IllegalArgumentException("The path is empty once the message is filled in");
    }
    refuseClimbing(path, all.indexOf(path), pieces);
    return all.toString(); // white space and all, as render gives it: a file's name may end in some
  }

  /**
   * A run of a filled-in template.
   *
   * @param placeholder the placeholder the message filled in, as written; null for text the message
   *     has no say in (the template's own, a variable's, a secret's)
   */
  private record Filled(String text, String placeholder) {}

  /** The template cut where {@link #render} cuts it, each placeholder filled in. */
  private static List<Filled> filled(String template, Message message) {
    List<Filled> pieces = new ArrayList<>();
    StringBuilder typed = new StringBuilder();
    int i = 0;
    while (i < template.length()) {
      if (template.startsWith("\\{{", i)) {
        typed.append("{{");
        i += 3;
      } else if (template.startsWith("{{", i)) {
        String open = template.startsWith("{{{", i) ? "{{{" : "{{";
        int end = template.indexOf("}".repeat(open.length()), i + open.length());
        if (end < 0) throw new IllegalArgumentException("Unclosed '" + open + "' in text");
        String inside = template.substring(i + open.length(), end);
        end += open.length();
        String root = parse(pathOf(inside)).root();
        boolean operators = root.equals(VARIABLES) || root.equals(SECRETS);
        pieces.add(new Filled(typed.toString(), null));
        typed.setLength(0);
        pieces.add(
            new Filled(
                slotText(inside, message, false), operators ? null : template.substring(i, end)));
        i = end;
      } else {
        typed.append(template.charAt(i++));
      }
    }
    pieces.add(new Filled(typed.toString(), null));
    return pieces;
  }

  /**
   * Refuses a ".." between separators unless both dots stand together in the author's text. The
   * first colon ends a part too while no separator came before it: it ends a file area's name.
   */
  private static void refuseClimbing(String path, int first, List<Filled> pieces) {
    int start = 0;
    for (int i = 0; i <= path.length(); i++) {
      if (i < path.length() && !separator(path.charAt(i)) && !(start == 0 && path.charAt(i) == ':'))
        continue;
      if (i - start == 2 && path.startsWith("..", start)) {
        int last = pieceAt(first + start + 1, pieces);
        for (int p = pieceAt(first + start, pieces); p <= last; p++) {
          if (pieces.get(p).placeholder() != null) {
            throw refused(pieces.get(p), "brings a \"..\" into the path");
          }
        }
      }
      start = i + 1;
    }
  }

  private static IllegalArgumentException refused(Filled p, String what) {
    return new IllegalArgumentException(
        "The value of "
            + p.placeholder()
            + " in the message "
            + what
            + ", so the message could choose a place outside the one the setting names");
  }

  /** A backslash too: some systems read it as a slash. */
  private static boolean separator(char c) {
    return c == '/' || c == '\\';
  }

  /** The index of the piece that holds the character at this place of the whole text. */
  private static int pieceAt(int place, List<Filled> pieces) {
    int end = 0;
    for (int p = 0; p < pieces.size(); p++) {
      end += pieces.get(p).text().length();
      if (place < end) return p;
    }
    throw new IllegalStateException("No character " + place);
  }

  private static String render(String template, Message message, boolean shown) {
    if (template == null || template.indexOf('{') < 0) {
      return template;
    }
    StringBuilder out = new StringBuilder();
    int i = 0;
    while (i < template.length()) {
      if (template.startsWith("\\{{", i)) {
        out.append("{{");
        i += 3;
      } else if (template.startsWith("{{{", i)) {
        int end = template.indexOf("}}}", i + 3);
        if (end < 0) {
          throw new IllegalArgumentException("Unclosed '{{{' in text");
        }
        out.append(slotText(template.substring(i + 3, end), message, shown));
        i = end + 3;
      } else if (template.startsWith("{{", i)) {
        int end = template.indexOf("}}", i + 2);
        if (end < 0) {
          throw new IllegalArgumentException("Unclosed '{{' in text");
        }
        out.append(slotText(template.substring(i + 2, end), message, shown));
        i = end + 2;
      } else {
        out.append(template.charAt(i));
        i++;
      }
    }
    return out.toString();
  }

  /**
   * Renders a template for a URL field (see "Templates in URLs" in {@code docs/paths.md}).
   * Values are turned into text as in {@link #render}: strings as they are, other values as JSON,
   * and a missing path or a JSON null as nothing (the empty text), in every part of the URL.
   *
   * <ol>
   *   <li><b>Whole field:</b> if the template, stripped, is exactly one {@code {{path}}} or {@code
   *       {{{path}}}}, the value is returned as it is, so a field holding a whole URL keeps
   *       working.
   *   <li><b>Before the path starts</b> (scheme, user info, host and port): a {@code {{path}}}
   *       there is refused; a {@code {{{path}}}} there is inserted as it is, and so is a {@code
   *       {{vars.name}}} (since 0.18: a namespace variable is the operator's configuration, such as
   *       a base address, not message data). Where the path starts
   *       is decided from the template's own text alone, never from the values: if the text
   *       outside placeholders starts with {@code //} (a protocol-relative URL), or contains
   *       {@code ://} with no {@code /}, {@code ?} or {@code #} before it, the path starts at the
   *       first {@code /}, {@code ?} or {@code #} after that {@code //}; otherwise at the first
   *       {@code /}, {@code ?} or {@code #} of the text. A
   *       placeholder that comes before that character (directly before it counts) is before the
   *       path; with no such character, every placeholder is.
   *   <li><b>Everywhere else</b> (path, query, fragment): the value of a {@code {{path}}} is
   *       percent-encoded as a URI component: UTF-8, {@code A-Z a-z 0-9 - . _ ~} kept, every other
   *       byte as {@code %XX} (so {@code /}, {@code ?}, {@code &}, {@code =}, {@code #}, {@code %},
   *       {@code +} are encoded and a space becomes {@code %20}). A value that is already encoded
   *       is encoded again ({@code a%20b} becomes {@code a%2520b}): on purpose, since a value
   *       cannot say whether its {@code %} is meant literally. A value that is exactly {@code .}
   *       or {@code ..} is refused (it would be a dot segment, and {@code %2E} is turned back into
   *       a dot by normalisers). A {@code {{{path}}}} is inserted as it is.
   * </ol>
   *
   * <p>The template's own text is never encoded, and {@code \{{} means {@code {{} as in {@link
   * #render}.
   *
   * @throws IllegalArgumentException if a path is invalid, a placeholder is not closed, or a
   *     {@code {{path}}} is before the path of the URL; the message says which and what to write
   *     instead. Node types turn it into a {@link NodeError}, as they do for {@link #render}.
   *     {@link #checkUrlTemplate} finds all of these before deploy.
   */
  public static String renderUrl(String template, Message message) {
    return renderUrl(template, message, false, false);
  }

  /**
   * As {@link #renderUrl}, for showing the address (in a node's words, log or output): each secret
   * placeholder gives {@link #shownSecret}, inserted as it is (never encoded), and its value is
   * never read. Since 0.19.
   */
  public static String renderUrlShown(String template, Message message) {
    return renderUrl(template, message, false, true);
  }

  /**
   * Renders a template for a URL field that holds only a path, query and fragment, for node types
   * that add their own base address (such as {@code /me/messages/{{payload.id}}}). As {@link
   * #renderUrl}, except that the whole template is path, query and fragment: there is no host
   * rule, so every {@code {{path}}} is percent-encoded as a URI component (a value {@code a/b}
   * becomes {@code a%2Fb}; write {@code {{{path}}}} for a value meant as a sub-path). A whole-field
   * placeholder and every {@code {{{path}}}} are inserted as they are; a missing path or a JSON
   * null inserts nothing.
   *
   * <p>The result is returned stripped of surrounding spaces, and must be empty or start with
   * {@code /}, {@code ?} or {@code #}, never with {@code //}, and hold no backslash before its
   * query (a WHATWG URL parser reads a backslash as {@code /}, so {@code /} plus a backslash and a
   * host would name another host); anything else (such as {@code
   * @evil.example/x}, {@code evil.example}, or a whole {@code https://...} from a {@code
   * {{{path}}}}) is refused. That does not make the final address safe: <b>the caller must still
   * check that the address it builds is on its base address's scheme, host and port</b>, because
   * {@code Path} cannot know the base.
   *
   * @throws IllegalArgumentException if a path is invalid, a placeholder is not closed, or the
   *     result does not start as above (the message names the result)
   */
  public static String renderUrlPath(String template, Message message) {
    return renderUrl(template, message, true, false);
  }

  /** As {@link #renderUrlPath}, for showing: secrets as {@link #shownSecret}. Since 0.19. */
  public static String renderUrlPathShown(String template, Message message) {
    return renderUrl(template, message, true, true);
  }

  /**
   * The problems of a URL template that can be known without a message, for a node type's {@code
   * validate}: a {@code {{path}}} before the path of the URL (scheme, user info, host, port), an
   * unclosed placeholder, and an invalid path in a placeholder. Each is one text, ready to be a
   * {@link Problem} on the field. Empty if {@link #renderUrl} can render the template; null or
   * blank text has no problems (whether the field is required is the node type's business).
   */
  public static List<String> checkUrlTemplate(String text) {
    return checkUrl(text, false);
  }

  /**
   * As {@link #checkUrlTemplate}, for a template rendered with {@link #renderUrlPath}: an unclosed
   * placeholder, invalid paths, and a start that can never work (the template's own text starting
   * with anything but {@code /}, {@code ?} or {@code #}, or with {@code //}; or a {@code {{path}}}
   * at the start, whose encoded value cannot start with {@code /}). There is no host rule. A {@code
   * {{{path}}}} at the start depends on its value, so only {@link #renderUrlPath} checks it.
   */
  public static List<String> checkUrlPathTemplate(String text) {
    return checkUrl(text, true);
  }

  private static List<String> checkUrl(String template, boolean relative) {
    List<String> problems = new ArrayList<>();
    if (template == null) {
      return problems;
    }
    List<Piece> pieces = pieces(template, problems);
    boolean whole = isWholeField(template);
    UrlShape shape = relative ? UrlShape.RELATIVE : UrlShape.of(literalText(pieces));
    int at = 0;
    for (Piece p : pieces) {
      if (p.path() == null) {
        at += p.text().length();
        continue;
      }
      Path path;
      try {
        path = parse(pathOf(p.path()));
      } catch (IllegalArgumentException e) {
        problems.add("Invalid path in {{" + p.path().strip() + "}}: " + e.getMessage());
        continue;
      }
      if (!whole
          && !p.raw()
          && at <= shape.pathStart()
          && !path.isVariables()
          && !path.isSecret()) {
        problems.add(beforePathText(label(p.path(), path), shape, at));
      }
    }
    if (relative && !whole) {
      problems.addAll(pathOnlyStartProblems(pieces));
    }
    if (relative && backslashBeforeQuery(literalText(pieces))) {
      problems.add(
          "A path-only URL must not hold a '\\' before its query, as some parsers read it as '/'");
    }
    return problems;
  }

  /** Whether a text holds a backslash before its first {@code ?} or {@code #}. */
  private static boolean backslashBeforeQuery(String text) {
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '?' || c == '#') {
        return false;
      }
      if (c == '\\') {
        return true;
      }
    }
    return false;
  }

  /**
   * What the template alone says about how a path-only URL starts: its own text must start with
   * '/', '?' or '#' and not '//'; a {@code {{path}}} at the start is encoded, so it can never start
   * with '/'.
   */
  private static List<String> pathOnlyStartProblems(List<Piece> pieces) {
    List<Piece> rest = new ArrayList<>(pieces);
    if (!rest.isEmpty() && rest.getFirst().path() == null) {
      String lead = rest.getFirst().text().stripLeading();
      if (lead.isEmpty()) {
        rest.removeFirst();
      } else {
        rest.set(0, new Piece(lead, null, false));
      }
    }
    if (rest.isEmpty()) {
      return List.of();
    }
    Piece first = rest.getFirst();
    if (first.path() == null) {
      String t = first.text();
      if (t.startsWith("//")) {
        return List.of("A path-only URL must not start with '//': that names another host");
      }
      if (!(t.startsWith("/") || t.startsWith("?") || t.startsWith("#"))) {
        return List.of("A path-only URL must start with '/', '?' or '#', not '" + t + "'");
      }
      return List.of();
    }
    if (!first.raw()) {
      String p = first.path().strip();
      return List.of(
          "{{"
              + p
              + "}} starts the path-only URL, but its value is encoded and so cannot start with"
              + " '/'; write {{{"
              + p
              + "}}} to insert it as it is");
    }
    return List.of();
  }

  private static boolean isWholeField(String template) {
    try {
      List<Piece> whole = pieces(template.strip());
      return whole.size() == 1 && whole.getFirst().path() != null;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private static String literalText(List<Piece> pieces) {
    StringBuilder literal = new StringBuilder();
    for (Piece p : pieces) {
      if (p.path() == null) {
        literal.append(p.text());
      }
    }
    return literal.toString();
  }

  private static String beforePathText(String path, UrlShape shape, int at) {
    return "{{"
        + path
        + "}} is "
        + shape.partAt(at)
        + "; write {{{"
        + path
        + "}}} to insert it as it is";
  }

  private static String renderUrl(
      String template, Message message, boolean relative, boolean shown) {
    if (template == null) {
      return null;
    }
    String result = renderUrlPieces(template, message, relative, shown);
    if (relative) {
      result = result.strip();
      if (!result.isEmpty()
          && (!(result.startsWith("/") || result.startsWith("?") || result.startsWith("#"))
              || result.startsWith("//"))) {
        throw new IllegalArgumentException(
            "A path-only URL must start with '/', '?' or '#' (and not '//'), not '"
                + inWords(template, message, shown, result)
                + "'");
      }
      if (backslashBeforeQuery(result)) {
        throw new IllegalArgumentException(
            "A path-only URL must not hold a '\\' before its query, as some parsers read it as"
                + " '/' (so '/\\host' would name another host), not '"
                + inWords(template, message, shown, result)
                + "'");
      }
    }
    return result;
  }

  /**
   * A rendered address as words may show it: as it is when it was rendered for showing or names no
   * secret, else rendered again for showing (each secret as {@link #shownSecret}, never its value).
   */
  private static String inWords(String template, Message message, boolean shown, String result) {
    if (shown || templatePaths(template).stream().noneMatch(Path::namesSecret)) {
      return result;
    }
    return renderUrlPieces(template, message, true, true).strip();
  }

  /** Whether a placeholder's path reads a secret (decided by the parsed path, never its text). */
  private static boolean namesSecret(String path) {
    try {
      return parse(path).isSecret();
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private static String renderUrlPieces(
      String template, Message message, boolean relative, boolean shown) {
    List<Piece> pieces = pieces(template);
    List<Piece> whole = pieces(template.strip());
    if (whole.size() == 1 && whole.getFirst().path() != null) {
      return slotText(whole.getFirst().path(), message, shown);
    }
    // The template's own text (outside placeholders), and where each placeholder sits in it.
    UrlShape shape = relative ? UrlShape.RELATIVE : UrlShape.of(literalText(pieces));
    StringBuilder out = new StringBuilder();
    int at = 0;
    for (Piece p : pieces) {
      if (p.path() == null) {
        out.append(p.text());
        at += p.text().length();
        continue;
      }
      Path path = parse(pathOf(p.path()));
      boolean beforePath = at <= shape.pathStart();
      // a namespace variable before the path (a base address) is the operator's own
      // configuration, not message data: inserted as it is
      boolean asIs = p.raw() || (beforePath && path.isVariables());
      // a secret is encoded wherever it stands, before the path too (user info: me:{{secrets.pw}}@)
      if (beforePath && !asIs && !path.isSecret()) {
        throw new IllegalArgumentException(beforePathText(label(p.path(), path), shape, at));
      }
      if (shown && path.isSecret()) {
        out.append(shownSecret(path.secretName()));
        continue;
      }
      String text = isJson(p.path()) ? jsonText(path.read(message)) : valueText(path.read(message));
      if (!asIs && path.isSecret() && (text.equals(".") || text.equals(".."))) {
        // never the value in words
        throw new IllegalArgumentException(
            "{{"
                + path
                + "}} would be a dot segment in the URL and could climb out of its path");
      }
      if (!asIs && (text.equals(".") || text.equals(".."))) {
        // '.' is unreserved, so encoding would keep it; %2E would be turned back by normalisers.
        throw new IllegalArgumentException(
            "{{"
                + path
                + "}} is '"
                + text
                + "', which would be a dot segment in the URL and could climb out of its path");
      }
      out.append(asIs ? text : encodeComponent(text));
    }
    return out.toString();
  }

  /**
   * Every path written as {@code {{path}}} or {@code {{{path}}}} in a text, for validation; for
   * {@code {{json path}}} the path alone. An unclosed placeholder gives the rest of the text, which
   * is then reported as an invalid path.
   */
  public static List<String> templatePaths(String template) {
    List<String> paths = new ArrayList<>();
    if (template == null) {
      return paths;
    }
    int i = 0;
    while (i < template.length()) {
      if (template.startsWith("\\{{", i)) {
        i += 3;
      } else if (template.startsWith("{{{", i)) {
        int end = template.indexOf("}}}", i + 3);
        if (end < 0) {
          paths.add(template.substring(i + 3));
          break;
        }
        paths.add(pathOf(template.substring(i + 3, end)).strip());
        i = end + 3;
      } else if (template.startsWith("{{", i)) {
        int end = template.indexOf("}}", i + 2);
        if (end < 0) {
          paths.add(template.substring(i + 2));
          break;
        }
        paths.add(pathOf(template.substring(i + 2, end)).strip());
        i = end + 2;
      } else {
        i++;
      }
    }
    return paths;
  }

  /**
   * Whether a placeholder's inside is the JSON form, {@code json path}: the word, then white space.
   */
  private static boolean isJson(String inside) {
    String s = inside.strip();
    return s.length() > 4 && s.startsWith("json") && Character.isWhitespace(s.charAt(4));
  }

  /** The path written in a placeholder's inside, without the {@code json} word. */
  private static String pathOf(String inside) {
    return isJson(inside) ? inside.strip().substring(4).strip() : inside;
  }

  /** A placeholder as it is written back in words: {@code json path} or {@code path}. */
  private static String label(String inside, Path path) {
    return isJson(inside) ? "json " + path : path.toString();
  }

  /** A placeholder's inside rendered: its value as template text, or as JSON in the JSON form. */
  private static String slotText(String inside, Message message, boolean shown) {
    Path path = parse(pathOf(inside));
    if (shown && path.isSecret()) {
      String s = shownSecret(path.secretName());
      return isJson(inside) ? JSON.stringNode(s).toString() : s;
    }
    return isJson(inside) ? jsonText(path.read(message)) : valueText(path.read(message));
  }

  /** A value as JSON text: strings quoted and escaped, absent (missing or null) as null. */
  private static String jsonText(JsonNode v) {
    return v == null || v.isNull() || v.isMissingNode() ? "null" : v.toString();
  }

  /** A value as template text: strings as they are, other values as JSON, absent as nothing. */
  private static String valueText(JsonNode v) {
    if (v == null || v.isNull()) {
      return "";
    }
    return v.isString() ? v.asString() : v.toString();
  }

  private static final char[] HEX = "0123456789ABCDEF".toCharArray();

  /** Percent-encodes text as a URI component: UTF-8, only {@code A-Z a-z 0-9 - . _ ~} kept. */
  static String encodeComponent(String text) {
    StringBuilder b = new StringBuilder(text.length());
    for (byte x : text.getBytes(StandardCharsets.UTF_8)) {
      int c = x & 0xFF;
      if ((c >= 'A' && c <= 'Z')
          || (c >= 'a' && c <= 'z')
          || (c >= '0' && c <= '9')
          || c == '-'
          || c == '.'
          || c == '_'
          || c == '~') {
        b.append((char) c);
      } else {
        b.append('%').append(HEX[c >> 4]).append(HEX[c & 0xF]);
      }
    }
    return b.toString();
  }

  /** A piece of a template: its own text (path null), or a placeholder ({@code raw} = triple). */
  private record Piece(String text, String path, boolean raw) {}

  /** Splits a template into its own text and placeholders, with the rules of {@link #render}. */
  private static List<Piece> pieces(String template) {
    return pieces(template, null);
  }

  /**
   * As {@link #pieces(String)}; with a problems list, an unclosed placeholder is added to it and
   * the rest of the text is taken as text, instead of throwing.
   */
  private static List<Piece> pieces(String template, List<String> problems) {
    List<Piece> pieces = new ArrayList<>();
    StringBuilder text = new StringBuilder();
    int i = 0;
    while (i < template.length()) {
      if (template.startsWith("\\{{", i)) {
        text.append("{{");
        i += 3;
      } else if (template.startsWith("{{", i)) {
        boolean raw = template.startsWith("{{{", i);
        String close = raw ? "}}}" : "}}";
        int open = raw ? 3 : 2;
        int end = template.indexOf(close, i + open);
        if (end < 0) {
          String unclosed = "Unclosed '" + (raw ? "{{{" : "{{") + "' in text";
          if (problems == null) {
            throw new IllegalArgumentException(unclosed);
          }
          problems.add(unclosed);
          text.append(template, i, template.length());
          break;
        }
        if (!text.isEmpty()) {
          pieces.add(new Piece(text.toString(), null, false));
          text.setLength(0);
        }
        pieces.add(new Piece(null, template.substring(i + open, end), raw));
        i = end + close.length();
      } else {
        text.append(template.charAt(i));
        i++;
      }
    }
    if (!text.isEmpty()) {
      pieces.add(new Piece(text.toString(), null, false));
    }
    return pieces;
  }

  /**
   * Where the path of a URL starts in a template's own text, and the names of the parts before it.
   *
   * @param literal the template's text outside placeholders
   * @param authorityStart index just after {@code ://} (or after a leading {@code //} of a
   *     protocol-relative URL), or -1 if the text has neither
   * @param pathStart index of the first {@code /}, {@code ?} or {@code #} of the path, or the
   *     text's length if there is none, or -1 if the whole text is path
   */
  private record UrlShape(String literal, int authorityStart, int pathStart) {

    /** A template that is only path, query and fragment: nothing comes before the path. */
    static final UrlShape RELATIVE = new UrlShape("", -1, -1);

    static UrlShape of(String literal) {
      int lead = 0;
      while (lead < literal.length() && Character.isWhitespace(literal.charAt(lead))) {
        lead++;
      }
      if (literal.startsWith("//", lead)) { // protocol-relative: //host/path
        return new UrlShape(literal, lead + 2, firstDelimiter(literal, lead + 2));
      }
      int first = firstDelimiter(literal, 0);
      int scheme = literal.indexOf("://");
      if (scheme >= 0 && first == scheme + 1) {
        return new UrlShape(literal, scheme + 3, firstDelimiter(literal, scheme + 3));
      }
      return new UrlShape(literal, -1, first);
    }

    private static int firstDelimiter(String s, int from) {
      for (int i = from; i < s.length(); i++) {
        char c = s.charAt(i);
        if (c == '/' || c == '?' || c == '#') {
          return i;
        }
      }
      return s.length();
    }

    /** Where a placeholder at this place (before the path) is, for the error message. */
    String partAt(int at) {
      if (authorityStart < 0) {
        return "before the first '/', '?' or '#' of the URL";
      }
      if (at < authorityStart) {
        return "in the scheme of the URL";
      }
      String authority = literal.substring(authorityStart, pathStart);
      int rel = at - authorityStart;
      int userEnd = authority.lastIndexOf('@');
      if (userEnd >= rel) {
        return "in the user info of the URL";
      }
      String hostPort = authority.substring(userEnd + 1, rel);
      int bracket = hostPort.lastIndexOf(']');
      if (hostPort.startsWith("[") && bracket < 0) {
        return "in the host part of the URL"; // inside an IPv6 address
      }
      return hostPort.indexOf(':', Math.max(bracket, 0)) >= 0
          ? "in the port of the URL"
          : "in the host part of the URL";
    }
  }
}
