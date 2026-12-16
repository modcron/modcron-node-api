// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Where a node type sits in the palette's input / process / output reading of a flow. Declared on
 * {@link NodeType#palettePart()}; the server works it out when a type leaves it at {@link
 * #AUTO}. Since Node API 0.17.
 */
public enum PalettePart {
  /**
   * The server works it out: a trigger is an input; a node with no output other than its error
   * output, and no way to get one from its config, is an output; everything else is a process. The
   * default. The server uses it too for a value it cannot honour (for example {@link #INPUT} on a
   * node that is not a trigger), and a plugin is never refused for it.
   */
  AUTO,
  /**
   * A way in: a trigger. Only a trigger can be one; on any other type the server uses {@link
   * #AUTO}.
   */
  INPUT,
  /** Takes a message and passes on a message: most nodes. */
  PROCESS,
  /**
   * A way out: a node whose job is to send the message somewhere else (Link Out, File Write, MQTT
   * Out, TCP Out, Tool Result), even if it also passes it on. A trigger cannot be one: the server
   * uses {@link #AUTO}.
   */
  OUTPUT
}
