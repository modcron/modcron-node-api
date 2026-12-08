// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * One parameter a PARAMS field's form draws an input for (since Node API 0.6; {@link
 * Field#paramsFrom()}): a flat list, as a service describes its call, not a JSON schema.
 *
 * @param name the key it is saved under
 * @param type "string", "number", "boolean" or "enum"
 * @param required whether the form, and the draft check while the list is known, asks for it
 * @param description a line under the input, or null
 * @param defaultValue what the form fills in, or null
 * @param enumValues for "enum": the choices; else empty
 */
public record Param(
    String name,
    String type,
    boolean required,
    String description,
    JsonNode defaultValue,
    List<String> enumValues) {
  public static final List<String> TYPES = List.of("string", "number", "boolean", "enum");

  public Param {
    java.util.Objects.requireNonNull(name, "name");
    if (type == null || !TYPES.contains(type))
      throw new IllegalArgumentException(
          "A parameter's type is one of " + TYPES + ", not " + type + " (" + name + ")");
    enumValues = enumValues == null ? List.of() : List.copyOf(enumValues);
  }
}
