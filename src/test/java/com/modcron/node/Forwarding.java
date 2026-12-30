// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import java.util.List;

/** A message that answers as another one does, for a test that changes one of its answers. */
interface Forwarding extends Message {
  Message m();

  default String id() { return m().id(); }

  default String parentId() { return m().parentId(); }

  default String traceId() { return m().traceId(); }

  default JsonNode payload() { return m().payload(); }

  default Set<String> tags() { return m().tags(); }

  default int priority() { return m().priority(); }

  default Map<String, Attachment> attachments() { return m().attachments(); }

  default ErrorRecord error() { return m().error(); }

  default List<Hop> history() { return m().history(); }

  default Message withPayload(JsonNode p) { throw new UnsupportedOperationException(); }

  default Message withValueAt(String path, JsonNode v) { throw new UnsupportedOperationException(); }

  default JsonNode valueAt(String path) { return m().valueAt(path); }

  default Message withTags(Set<String> t) { throw new UnsupportedOperationException(); }

  default Message withPriority(int p) { throw new UnsupportedOperationException(); }

  default Message withAttachment(String name, String type, byte[] bytes) { throw new UnsupportedOperationException(); }

  default Message withoutAttachment(String name) { throw new UnsupportedOperationException(); }

  default Message withReplyHandle(PendingReply r) { throw new UnsupportedOperationException(); }

  default Hop previous(int back) { return m().previous(back); }

  default Hop previousByType(String t) { return m().previousByType(t); }

  default Hop previousByName(String n) { return m().previousByName(n); }
}
