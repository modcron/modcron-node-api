// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Builds config records the way the engine binds a node's config: fields that are not given take
 * their {@code @Field(defaultValue)}, groups (nested records) are filled with their own defaults,
 * and durations may be written as {@code "30s"}, {@code "5m"}, a number of seconds or ISO-8601. For
 * tests, and for nodes that make inner nodes, so no config is written as a JSON string.
 *
 * <pre>{@code
 * Change.Config c = Configs.build(Change.Config.class, Map.of("priority", 2));
 * Delay.Config d = Configs.defaults(Delay.Config.class);
 * }</pre>
 */
public final class Configs {
  private static final JsonMapper MAPPER =
      JsonMapper.builder()
          .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
          .build();
  private static final JsonNodeFactory F = JsonNodeFactory.instance;
  private static final Pattern FRIENDLY_DURATION =
      Pattern.compile("^\\s*(\\d+(?:\\.\\d+)?)\\s*(ms|s|m|h|d)\\s*$", Pattern.CASE_INSENSITIVE);

  private Configs() {}

  /**
   * For the engine; a plugin has no reason to call it; calling it only costs a re-read of types.
   *
   * <p>Forgets the config record types bound so far. The engine calls it when it replaces or
   * removes a plugin: the binding caches would otherwise keep the old plugin's classes, and with
   * them its whole class loader, for the life of the server. It is public only because the engine
   * is another module, and is not part of the contract with plugins.
   */
  public static void forgetTypes() {
    MAPPER.clearCaches();
  }

  /** A config that does not fit its record. */
  public static final class ConfigError extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;
    private final String field;

    ConfigError(String field, String message) {
      super(message);
      this.field = field;
    }

    /** The field it concerns, such as {@code timeout} or {@code server.port}, or null. */
    public String field() {
      return field;
    }
  }

  /** The config with every field at its default. */
  public static <C extends Record> C defaults(Class<C> type) {
    return fromJson(type, null);
  }

  /**
   * A config built from values by field name; fields not given take their defaults. A value may be
   * a {@code JsonNode}, a string, number, boolean, enum, {@code Duration}, list, map or record.
   *
   * @throws ConfigError if the values do not fit the record
   */
  public static <C extends Record> C build(Class<C> type, Map<String, ?> values) {
    JsonNode json;
    try {
      ObjectNode o = F.objectNode();
      for (Map.Entry<String, ?> e : values.entrySet()) {
        Object v = e.getValue();
        o.set(
            e.getKey(),
            v instanceof Duration d ? F.stringNode(d.toString()) : MAPPER.valueToTree(v));
      }
      json = o;
    } catch (RuntimeException e) {
      throw new ConfigError(null, "The values cannot be turned into JSON: " + e.getMessage());
    }
    return fromJson(type, json);
  }

  /**
   * A config from config JSON (an object, or null for all defaults), exactly as the engine binds a
   * node's config.
   *
   * @throws ConfigError if it does not fit the record
   */
  public static <C extends Record> C fromJson(Class<C> type, JsonNode config) {
    if (type == NoConfig.class) {
      return type.cast(new NoConfig());
    }
    if (config != null && !config.isNull() && !config.isObject()) {
      throw new ConfigError(null, "The config must be a JSON object");
    }
    JsonNode prepared = withDefaults(config, type);
    try {
      return MAPPER.treeToValue(prepared, type);
    } catch (tools.jackson.databind.DatabindException e) {
      String field = fieldOf(e);
      throw new ConfigError(field, plainProblem(field, e));
    } catch (RuntimeException e) {
      // a record's own check (its constructor) refused the values: its message is the node type's
      Throwable cause = e.getCause() != null ? e.getCause() : e;
      String msg = cause.getMessage() == null ? "" : cause.getMessage();
      int nl = msg.indexOf('\n');
      throw new ConfigError(
          null,
          msg.isBlank()
              ? "The config does not fit this node type"
              : "The config does not fit: " + (nl > 0 ? msg.substring(0, nl) : msg));
    }
  }

  /** Where a binding problem is, as a field name such as {@code rules[0].operator}, or null. */
  private static String fieldOf(tools.jackson.databind.DatabindException e) {
    StringBuilder b = new StringBuilder();
    for (var ref : e.getPath()) {
      if (ref.getPropertyName() != null) {
        if (!b.isEmpty()) {
          b.append('.');
        }
        b.append(ref.getPropertyName());
      } else if (ref.getIndex() >= 0) {
        b.append('[').append(ref.getIndex()).append(']');
      }
    }
    return b.isEmpty() ? null : b.toString();
  }

  /**
   * A binding problem in plain words: what the field takes, and the value it was given. Never a
   * Java type name.
   */
  /**
   * The option a mistyped value was most likely meant to be: ignoring case, at
   * most one edit away for a value of up to 4 characters and two for a longer one, and only when
   * one option is closest; else null. The engine's draft check uses the same rule.
   */
  private static String closest(String given, List<String> options) {
    if (given.isEmpty()) return null;
    int limit = given.length() <= 4 ? 1 : 2;
    String best = null;
    int bestD = Integer.MAX_VALUE;
    boolean tie = false;
    for (String o : options) {
      if (Math.abs(o.length() - given.length()) > limit) continue; // never close; no matrix
      String a = given.toLowerCase(java.util.Locale.ROOT), b = o.toLowerCase(java.util.Locale.ROOT);
      int[][] d = new int[a.length() + 1][b.length() + 1];
      for (int i = 0; i <= a.length(); i++) d[i][0] = i;
      for (int j = 0; j <= b.length(); j++) d[0][j] = j;
      for (int i = 1; i <= a.length(); i++)
        for (int j = 1; j <= b.length(); j++) {
          int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
          d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
          if (i > 1
              && j > 1
              && a.charAt(i - 1) == b.charAt(j - 2)
              && a.charAt(i - 2) == b.charAt(j - 1))
            d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
        }
      int dist = d[a.length()][b.length()];
      if (dist < bestD) {
        best = o;
        bestD = dist;
        tie = false;
      } else if (dist == bestD) {
        tie = true;
      }
    }
    return best != null && bestD <= limit && !tie && !best.equals(given) ? best : null;
  }

  private static String plainProblem(String field, tools.jackson.databind.DatabindException e) {
    String where = field == null ? "The config" : "Field '" + field + "'";
    if (e instanceof tools.jackson.databind.exc.ValueInstantiationException
        && e.getCause() != null
        && e.getCause().getMessage() != null) {
      // the config record's own check refused the values: its message is the node type's
      return (field == null ? "" : where + ": ") + e.getCause().getMessage();
    }
    Class<?> target =
        e instanceof tools.jackson.databind.exc.MismatchedInputException m
            ? m.getTargetType()
            : null;
    String given = "";
    if (e instanceof tools.jackson.databind.exc.InvalidFormatException f && f.getValue() != null) {
      given = " (not " + MAPPER.valueToTree(f.getValue()) + ")";
    }
    if (target == null) {
      return where + " has a value of the wrong kind";
    }
    if (target.isEnum()) {
      List<String> names = new java.util.ArrayList<>();
      for (Object c : target.getEnumConstants()) {
        JsonNode n = MAPPER.valueToTree(c);
        names.add(n.isString() ? n.asString() : n.toString());
      }
      String hint = "";
      if (e instanceof tools.jackson.databind.exc.InvalidFormatException f
          && f.getValue() instanceof String s) {
        String c = closest(s, names);
        if (c != null) hint = ". Did you mean \"" + c + "\"?";
      }
      return where + " must be one of: " + String.join(", ", names) + given + hint;
    }
    String takes;
    if (Number.class.isAssignableFrom(target)
        || (target.isPrimitive() && target != boolean.class && target != char.class)) {
      takes =
          target == Integer.class
                  || target == int.class
                  || target == Long.class
                  || target == long.class
                  || target == Short.class
                  || target == short.class
              ? "a whole number"
              : "a number";
    } else if (target == Boolean.class || target == boolean.class) {
      takes = "true or false";
    } else if (CharSequence.class.isAssignableFrom(target) || target == char.class) {
      takes = "text";
    } else if (java.util.Collection.class.isAssignableFrom(target) || target.isArray()) {
      takes = "a list";
    } else if (Map.class.isAssignableFrom(target) || target.isRecord()) {
      takes = "an object";
    } else if (target == Duration.class) {
      takes = "a duration such as 30s, 5m or 1h";
    } else {
      return where + " has a value of the wrong kind" + given;
    }
    return where + " must be " + takes + given;
  }

  /** The config JSON with defaults filled in, groups filled, and durations made ISO-8601. */
  private static ObjectNode withDefaults(JsonNode config, Class<?> type) {
    return prepare(config, type, "");
  }

  /**
   * Whether a component is a group: a record shown as its own fields (AUTO on a record type, or
   * GROUP).
   */
  private static boolean isGroup(RecordComponent rc) {
    if (!rc.getType().isRecord() || rc.getType() == NoConfig.class) {
      return false;
    }
    Field f = rc.getAnnotation(Field.class);
    FieldKind k = f == null ? FieldKind.AUTO : f.kind();
    return k == FieldKind.AUTO || k == FieldKind.GROUP;
  }

  private static ObjectNode prepare(JsonNode config, Class<?> type, String prefix) {
    ObjectNode out = F.objectNode();
    if (config != null && config.isObject()) {
      out.setAll((ObjectNode) config);
    }
    if (!type.isRecord()) {
      return out;
    }
    for (RecordComponent rc : type.getRecordComponents()) {
      String name = rc.getName();
      Field f = rc.getAnnotation(Field.class);
      JsonNode v = out.get(name);
      if ((v == null || v.isNull()) && f != null && !f.defaultValue().isEmpty()) {
        v = defaultValue(f);
        out.set(name, v);
      }
      if ((v == null || v.isNull()) && isGroup(rc)) {
        v = F.objectNode(); // an absent group binds with its own defaults
      }
      if (v == null || v.isNull()) {
        continue;
      }
      if (rc.getType() == Duration.class) {
        out.set(name, durationNode(prefix + name, v));
      } else if (rc.getType() == List.class) {
        Class<?> element = listElement(rc.getGenericType());
        if (element != null && element.isRecord() && v.isArray()) {
          ArrayNode rows = F.arrayNode();
          for (JsonNode row : v) {
            rows.add(prepare(row, element, prefix + name + "[" + rows.size() + "]."));
          }
          out.set(name, rows);
        }
      } else if (rc.getType().isRecord() && v.isObject()) {
        out.set(name, prepare(v, rc.getType(), prefix + name + "."));
      }
    }
    return out;
  }

  /** A field's default as JSON: its JSON text, or the text itself if it is not JSON. */
  private static JsonNode defaultValue(Field f) {
    if (f == null || f.defaultValue().isEmpty()) {
      return null;
    }
    try {
      return MAPPER.readTree(f.defaultValue());
    } catch (RuntimeException e) {
      return F.stringNode(f.defaultValue());
    }
  }

  private static JsonNode durationNode(String field, JsonNode v) {
    if (v.isNumber()) {
      return F.stringNode(Duration.ofMillis((long) (v.asDouble() * 1000)).toString());
    }
    String s = v.asString();
    Matcher m = FRIENDLY_DURATION.matcher(s);
    if (m.matches()) {
      double n = Double.parseDouble(m.group(1));
      long ms =
          switch (m.group(2).toLowerCase(Locale.ROOT)) {
            case "ms" -> (long) n;
            case "s" -> (long) (n * 1000);
            case "m" -> (long) (n * 60_000);
            case "h" -> (long) (n * 3_600_000);
            default -> (long) (n * 86_400_000);
          };
      return F.stringNode(Duration.ofMillis(ms).toString());
    }
    try {
      Duration.parse(s);
      return v;
    } catch (RuntimeException e) {
      throw new ConfigError(field, "Not a duration: '" + s + "' (use for example 30s, 5m, 1h)");
    }
  }

  private static Class<?> listElement(Type generic) {
    if (generic instanceof ParameterizedType p
        && p.getActualTypeArguments().length == 1
        && p.getActualTypeArguments()[0] instanceof Class<?> c) {
      return c;
    }
    return null;
  }
}
