// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * An earlier hop's payload was read that the message's history no longer keeps (the server setting
 * {@code modcron.message.history-payload-bytes}: the history keeps its newest payloads up to that
 * many bytes). Thrown only on a server whose operator set modcron.message.history-payload-bytes;
 * with it off (the default) nothing throws it. Unchecked, so a node that does not expect it lets
 * the message go to its error output with these words; test {@link Hop#payloadNotKept()} first
 * where an old payload is optional, without catching anything.
 */
public final class PayloadNotKept extends RuntimeException {
  private final transient Hop hop;

  public PayloadNotKept(Hop hop) {
    super(words(hop, null));
    this.hop = hop;
  }

  /** With where it was read, such as {@code previous(3).payload} or a path. */
  public PayloadNotKept(Hop hop, String where) {
    super(words(hop, where));
    this.hop = hop;
  }

  /** The entry whose payload is not kept. */
  public Hop hop() {
    return hop;
  }

  static String words(Hop hop, String where) {
    String node =
        hop.nodeName() != null && !hop.nodeName().isBlank()
            ? "'" + hop.nodeName() + "'"
            : hop.nodeId();
    return "The payload "
        + (where == null ? "" : "read by " + where + " ")
        + "of the hop from "
        + node
        + " (at "
        + hop.at()
        + ", "
        + (hop.payloadNotKept() == null ? "?" : hop.payloadNotKept().bytes())
        + " bytes) is not kept: a message's history keeps only its newest payloads up to"
        + " modcron.message.history-payload-bytes. Read an earlier node's result while it is"
        + " newer, or raise the setting.";
  }
}
