// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * What travels along a connection. Immutable: every {@code with...} returns a new message with the
 * same ids; the engine assigns a new own id and sets the parent id when it delivers. {@link
 * #payload()} is the node's own copy and may be changed, so may what {@link #history()} and {@link
 * #previous previous(...)} return; what {@link NodeHost#inbox()} shows is only to be read.
 */
public interface Message {
  String id();

  String parentId();

  String traceId();

  /**
   * The payload: the node's own copy, which it may change. It is made when the node first asks, and
   * every later call returns the same one, also through a message made from this one ({@code
   * withTags}, ...). A node that only passes a message on, holds it or hands it back needs none.
   *
   * <p>The copy counts as memory in use until the message is settled. The first copy a handler has
   * in hand always has room. Where the inboxes have no room for a further one (a handler that takes
   * several messages), a call in a handler waits for working memory: at most the server's result
   * wait, or the node's time limit per message if that is shorter. That limit does not count the
   * waiting. A plugin's own threads do not wait and are not refused.
   *
   * @throws Overloaded if no room came in time: let it go on, the message then leaves by the error
   *     output with these words
   * @throws WaitCancelled if the server ended the wait: let it go on. After a reset, or once the
   *     time to stop is over, the message leaves by the error output, once; it does not go back
   *     into the inbox
   */
  JsonNode payload();

  Set<String> tags();

  /** 0 to 9; 0 is the most urgent. Default 5. */
  int priority();

  Map<String, Attachment> attachments();

  /** Null unless it left by an error output. */
  ErrorRecord error();

  /**
   * Oldest first. A message carries its origin and its latest 100 entries: on a longer way (a loop
   * that runs for days) the entries between them are not carried, so the second entry is then not
   * the origin's next hop. The message log keeps every hop.
   *
   * @since 0.9 (bounded)
   */
  List<Hop> history();

  /**
   * The messages this one was built from with {@link #withSources}, first source first; empty for
   * an ordinary message. Descendants carry the list until a node builds a message from several
   * again.
   */
  default List<MessageRef> sources() {
    return List.of();
  }

  /**
   * A message built from several messages (Join, Batch): it has exactly one parent, one trace and
   * one history (and arrival time), all of the first source, and lists every source by id and trace
   * id. It keeps this message's payload, tags, priority and attachments, so set those first or
   * after; the first source's error record and HTTP reply handle (unless this message has one) come
   * with it.
   *
   * @param sources at least one; the first gives the ids, trace and history
   */
  default Message withSources(List<? extends Message> sources) {
    throw new UnsupportedOperationException("This message cannot list sources");
  }

  Message withPayload(JsonNode payload);

  /** Writes a value at a path (see the paths spec). Only under payload, or tags and priority. */
  Message withValueAt(String path, JsonNode value);

  /** The value at a path, or null if absent. */
  JsonNode valueAt(String path);

  /**
   * The namespace variables this message sees, as one JSON object of name to value, read by the
   * path root {@code vars} ({@link Path#VARIABLES}): those of the namespace of the node handling
   * it, as deployed now. Read-only and shared: never change it. Not part of the message: it is not
   * saved, logged or counted, and a message moving to a node of another namespace sees that
   * namespace's. Null (no variables) for a message the engine did not make, such as a test's own.
   *
   * @since 0.18
   */
  default JsonNode namespaceVariables() {
    return null;
  }

  /**
   * Told by {@link Path} when a {@code vars.name} path names a namespace variable that is not set,
   * so the engine can say so in the node's log (once per node and name). Does nothing by default.
   *
   * @since 0.18
   */
  default void namespaceVariableMissing(String name) {}

  /**
   * The value of the secret the node handling this message may use under that name, read by the
   * path root {@code secrets} ({@link Path#SECRETS}): its namespace's secret, else a server secret
   * shared with that namespace (the same lookup as {@link NodeHost#secret}), or null if there is
   * none. The message never holds the value: it is looked up when asked. Null for a message the
   * engine did not make, such as a test's own.
   *
   * @since 0.19
   */
  default String secretValue(String name) {
    return null;
  }

  Message withTags(Set<String> tags);

  Message withPriority(int priority);

  /**
   * This message with an attachment more. An attachment of the same name is replaced, in its place in
   * the order, and the node's log says so once. To say that a replace is meant, take the old one off
   * first: {@code m.withoutAttachment(name).withAttachment(...)}; the new one is then the last in the
   * order. For a name that is still free, {@link AttachmentNames#freeName}.
   *
   * <p>The bytes are copied: for small attachments. A node building a large one makes it from its
   * working memory without a copy, {@link MemoryLease#attachment}, and attaches that with {@link
   * #withAttachment(Attachment)}.
   */
  Message withAttachment(String name, String contentType, byte[] bytes);

  /**
   * Attaches an attachment made by the server (from working memory, {@link
   * MemoryLease#attachment}), as it is, under its own name; one of another kind is copied. An
   * attachment of the same name is replaced, as {@link #withAttachment(String, String, byte[])}
   * says.
   */
  default Message withAttachment(Attachment attachment) {
    return withAttachment(attachment.name(), attachment.contentType(), attachment.copyBytes());
  }

  /**
   * This message without the attachment of that name; as it is when it has none. One added after it
   * under the same name is the last in the order.
   */
  Message withoutAttachment(String name);

  /**
   * This message with one of its attachments under another name and content type. On a server the
   * data is shared, not copied, so it needs no working memory. The renamed attachment is the last in
   * the order. An attachment that has the new name already is replaced, as {@link
   * #withAttachment(String, String, byte[])} says.
   *
   * @param name the attachment's name now
   * @param newName its new name; the same one to change the content type only
   * @param newContentType its new content type, or null to keep the one it has
   * @throws IllegalArgumentException if the message has no attachment of that name
   * @since 0.25
   */
  default Message withAttachmentRenamed(String name, String newName, String newContentType) {
    Attachment a = attachments().get(name);
    if (a == null)
      throw new IllegalArgumentException("The message has no attachment named '" + name + "'");
    return withoutAttachment(name)
        .withoutAttachment(newName)
        .withAttachment(
            newName, newContentType == null ? a.contentType() : newContentType, a.copyBytes());
  }

  /** Attaches the answer owed to an HTTP request; descendants carry it. */
  Message withReplyHandle(PendingReply reply);

  /**
   * When this message entered this node's inbox; null for a message a trigger has just made. Kept
   * by the {@code with...} copies of it; set afresh when it enters the next inbox. In a simulation,
   * when the simulation started.
   */
  default java.time.Instant arrivedAt() {
    return null;
  }

  /**
   * Its place in the arrival order of this node's inbox: within one inbox, a lower number arrived
   * earlier. It never changes while the message waits, also when it is handed back as "not yet" and
   * offered again, taken and put back, moved to another inbox at a deploy, or saved over a restart.
   * Nothing more: the numbers are not consecutive, mean nothing across inboxes, and say nothing
   * about priority (the inbox orders by priority first). Travels with {@link #arrivedAt}; use it to
   * break a tie of equal arrival times. 0 outside an inbox (a trigger's new message, a simulation),
   * where it has no meaning.
   */
  default long arrivalSeq() {
    return 0;
  }

  /**
   * 1 = the node before this one; null if none, or if that hop is past what the message carries
   * (its latest 100 entries). The origin, however far back, is {@code history().getFirst()}.
   */
  Hop previous(int hopsBack);

  /** The most recent hop through a node of that node type, or null. */
  Hop previousByType(String nodeTypeId);

  /** The most recent hop through a node with that name, or null. */
  Hop previousByName(String nodeName);
}
