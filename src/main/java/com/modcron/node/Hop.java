// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * One entry of a message's history: the message as it left one node.
 *
 * <p>With the server setting {@code modcron.message.history-payload-bytes}, a message's history
 * keeps only its newest payloads up to that many bytes: an older entry keeps its line (node,
 * output, time, tags) and loses its payload ({@link #payloadNotKept()} says so and how large it
 * was). Reading such a payload ({@link #payload()}) throws {@link PayloadNotKept} in words, never a
 * silent null; read {@link #payloadNotKept()} first where an old payload is optional. Off by
 * default.
 *
 * <p>An attachment a later node removed from the message is no longer kept in its history: the
 * entries that carried it list it with {@link Attachment#kept()} false and the node that removed
 * it, and reading its data throws {@link AttachmentNotKept}.
 *
 * @param attachments the message's attachments as it left this node; one a later node removed is
 *     its description only ({@link Attachment#kept()} false)
 * @param payloadNotKept null, or why this entry's payload is not kept and how large it was; never
 *     set unless the server's operator set {@code modcron.message.history-payload-bytes}
 * @param serverId the server (or app) the node of this entry ran on, as it says of itself: made
 *     once and kept with its data, so the same server keeps its id across upgrades and moves (since
 *     Node API 0.10). Entries of a message that came from another server by a bridge carry that
 *     server's; an app's library has an id of its own. Opaque text: compare it, never read it.
 * @param serverName that server's name as it was set when the entry was made ({@code
 *     modcron.server-name}), for people; a later rename does not change it (since Node API 0.10)
 */
public record Hop(
    String nodeId,
    String nodeName,
    String nodeTypeId,
    String output,
    Instant at,
    JsonNode payload,
    Set<String> tags,
    int priority,
    Map<String, Attachment> attachments,
    NotKept payloadNotKept,
    String serverId,
    String serverName) {

  /**
   * Why an entry's payload is not kept: {@code reason} "history-limit" (the history keeps its
   * newest payloads up to the setting), {@code bytes} what it took.
   */
  public record NotKept(String reason, long bytes) {}

  public Hop {
    if (payloadNotKept != null) payload = null;
  }

  public Hop(
      String nodeId,
      String nodeName,
      String nodeTypeId,
      String output,
      Instant at,
      JsonNode payload,
      Set<String> tags,
      int priority,
      Map<String, Attachment> attachments) {
    this(nodeId, nodeName, nodeTypeId, output, at, payload, tags, priority, attachments, null);
  }

  /** An entry as before Node API 0.10: no server named (the engine names its own). */
  public Hop(
      String nodeId,
      String nodeName,
      String nodeTypeId,
      String output,
      Instant at,
      JsonNode payload,
      Set<String> tags,
      int priority,
      Map<String, Attachment> attachments,
      NotKept payloadNotKept) {
    this(
        nodeId,
        nodeName,
        nodeTypeId,
        output,
        at,
        payload,
        tags,
        priority,
        attachments,
        payloadNotKept,
        null,
        null);
  }

  /**
   * The payload as it left the node.
   *
   * @throws PayloadNotKept if the history no longer keeps it ({@link #payloadNotKept()}): only on a
   *     server whose operator set modcron.message.history-payload-bytes; test {@link
   *     #payloadNotKept()} first to read an earlier payload without catching anything
   */
  @Override
  public JsonNode payload() {
    if (payloadNotKept != null) throw new PayloadNotKept(this);
    return payload;
  }

  /**
   * The payload, or null when it is not kept: for code that reads an old payload if it is there.
   */
  public JsonNode payloadIfKept() {
    return payload;
  }

  /** This entry without its payload, said in {@link #payloadNotKept()}. */
  public Hop withoutPayload(String reason, long bytes) {
    return new Hop(
        nodeId,
        nodeName,
        nodeTypeId,
        output,
        at,
        null,
        tags,
        priority,
        attachments,
        new NotKept(reason, bytes),
        serverId,
        serverName);
  }
}
