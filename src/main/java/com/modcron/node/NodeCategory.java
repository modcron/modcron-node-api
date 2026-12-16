// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Labels a palette category that this plugin's node types use, such as {@code @NodeCategory(id =
 * "whatsapp", label = "WhatsApp (GOWA)")}. Declare it once per plugin, on any class in it: a {@code
 * package-info.java} or the plugin's service type are the natural places. Repeat it for several
 * categories. Label only: the palette orders categories itself.
 *
 * <p>The built-in categories (triggers, logic, code, flow-control, stores, output, general) are
 * labelled by the server and cannot be relabelled. A category no plugin labels is shown with a
 * label made from its id ({@code microsoft-365} → "Microsoft 365"). When two plugins label the same
 * id, the one loaded first keeps it and the other gets a warning.
 */
@Target({ElementType.TYPE, ElementType.PACKAGE})
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(NodeCategories.class)
public @interface NodeCategory {
  /** The category id, as in {@link NodeType#category()}: [a-z0-9][a-z0-9_-]*, up to 60. */
  String id();

  /** The label shown in the palette: plain text, 1 to 60 characters, no control characters. */
  String label();
}
