// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/** A minimal message for testing paths. */
record TestMessage(
    JsonNode payload, Set<String> tags, int priority, List<Hop> history, ErrorRecord error)
    implements Message {

  public String id() {
    return "m1";
  }

  public String parentId() {
    return "m0";
  }

  public String traceId() {
    return "t1";
  }

  public Map<String, Attachment> attachments() {
    return Map.of();
  }

  public Message withPayload(JsonNode p) {
    return new TestMessage(p, tags, priority, history, error);
  }

  public Message withValueAt(String path, JsonNode value) {
    return Path.parse(path).write(this, value);
  }

  public JsonNode valueAt(String path) {
    return Path.parse(path).read(this);
  }

  public Message withTags(Set<String> t) {
    return new TestMessage(payload, Set.copyOf(t), priority, history, error);
  }

  public Message withPriority(int p) {
    return new TestMessage(payload, tags, p, history, error);
  }

  public Message withAttachment(String name, String contentType, byte[] bytes) {
    throw new UnsupportedOperationException();
  }

  public Message withoutAttachment(String name) {
    return this;
  }

  public Message withReplyHandle(PendingReply reply) {
    return this;
  }

  public Hop previous(int hopsBack) {
    int i = history.size() - hopsBack;
    return hopsBack >= 1 && i >= 0 ? history.get(i) : null;
  }

  public Hop previousByType(String type) {
    for (int i = history.size() - 1; i >= 0; i--) {
      if (history.get(i).nodeTypeId().equals(type)) return history.get(i);
    }
    return null;
  }

  public Hop previousByName(String name) {
    for (int i = history.size() - 1; i >= 0; i--) {
      if (history.get(i).nodeName().equals(name)) return history.get(i);
    }
    return null;
  }
}
