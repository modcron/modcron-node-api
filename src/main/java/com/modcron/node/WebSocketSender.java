// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Sends to WebSocket connections of this node's namespace, by connection id or to every connection
 * on a path. Any node may use it; a processing node usually finds the connection id in the message
 * its WebSocket trigger emitted.
 */
public interface WebSocketSender {
  /**
   * Sends a text frame: queued for the connection, never waiting for its client to read. False if
   * there is no such open connection in this namespace, or it was closed because its client fell
   * too far behind.
   */
  boolean send(String connectionId, String text);

  /** Sends a binary frame. False if there is no such open connection in this namespace. */
  boolean send(String connectionId, byte[] data);

  /**
   * Sends a text frame to every open connection on a path of this namespace (as given to {@code
   * listen}), or made out to that URL with {@code connect}.
   *
   * @return how many connections it was sent to
   */
  int sendToAll(String path, String text);

  /** As {@link #sendToAll(String, String)}, with a binary frame. */
  int sendToAll(String path, byte[] data);

  /**
   * What a send to every connection on a path did: how many connections took the frame (it is
   * queued for each and goes out in order), and how many were dropped instead, closed because their
   * client did not read what was sent to it.
   */
  record Broadcast(int queued, int dropped) {}

  /**
   * As {@link #sendToAll(String, String)}, saying how many connections took the frame and how many
   * were dropped. A send never waits for a client to read: a frame is queued for each connection,
   * and one whose client falls too far behind is closed (1013).
   */
  default Broadcast broadcast(String path, String text) {
    return new Broadcast(sendToAll(path, text), 0);
  }

  /** As {@link #broadcast(String, String)}, with a binary frame. */
  default Broadcast broadcast(String path, byte[] data) {
    return new Broadcast(sendToAll(path, data), 0);
  }
}
