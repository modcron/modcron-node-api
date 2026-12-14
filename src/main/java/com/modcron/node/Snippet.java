// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A ready-made piece of code for a CODE field, offered in the editor's Insert menu (see {@link
 * Field#snippets()}). Choosing one inserts {@link #code()} at the cursor, on its own line at the
 * current indent. There are no placeholders and no parameters: the code is inserted as written, and
 * the person edits it. Since Node API 0.13.
 */
@Target({})
@Retention(RetentionPolicy.RUNTIME)
public @interface Snippet {
  /** What the snippet does, in a few words: "Get a node context value". Unique within its group. */
  String label();

  /** The heading it is listed under in the menu: "Context", "Outputs". Empty: listed ungrouped. */
  String group() default "";

  /** The code to insert. Not empty; end it with a line break. */
  String code();
}
