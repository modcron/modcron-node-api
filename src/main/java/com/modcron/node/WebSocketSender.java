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
   * the frame was not taken: there is no such open connection in this namespace, or it was closed
   * because its client fell too far behind, or the server has no memory for the frame. {@link
   * #trySend(String, String)} says which.
   *
   * <p>A text with half a character (a lone surrogate, as a script leaves when it cuts a string
   * inside an emoji) is refused with an unchecked exception before anything is queued. In a
   * handler it is the message's error, not a crash.
   */
  boolean send(String connectionId, String text);

  /**
   * Sends a binary frame. False if the frame was not taken; {@link #trySend(String, byte[])} says
   * why.
   */
  boolean send(String connectionId, byte[] data);

  /**
   * As {@link #send(String, String)}, saying why a frame was not taken. A host that cannot tell
   * answers {@link SendResult#NOT_OPEN} for every frame it did not take.
   *
   * @since 0.25
   */
  default SendResult trySend(String connectionId, String text) {
    return send(connectionId, text) ? SendResult.QUEUED : SendResult.NOT_OPEN;
  }

  /**
   * As {@link #trySend(String, String)}, with a binary frame.
   *
   * @since 0.25
   */
  default SendResult trySend(String connectionId, byte[] data) {
    return send(connectionId, data) ? SendResult.QUEUED : SendResult.NOT_OPEN;
  }

  /**
   * Sends a text frame to every open connection on a path of this namespace (as given to {@code
   * listen}), or made out to that URL with {@code connect}. A text with half a character is refused
   * as {@link #send(String, String)} says, before the first connection has it.
   *
   * @return how many connections it was sent to
   */
  int sendToAll(String path, String text);

  /** As {@link #sendToAll(String, String)}, with a binary frame. */
  int sendToAll(String path, byte[] data);

  /**
   * What a send to every connection on a path did: how many connections took the frame (it is
   * queued for each and goes out in order), and how many did not ({@code dropped}): closed, or closed
   * now because their client did not read what was sent to it, or still open but the server had no
   * memory for the frame. The node's log says which.
   */
  record Broadcast(int queued, int dropped) {}

  /**
   * As {@link #sendToAll(String, String)}, saying how many connections took the frame and how many
   * were dropped. A send never waits for a client to read: a frame is queued for each connection,
   * and one whose client falls too far behind is closed (1013). A text with half a character is
   * refused as {@link #send(String, String)} says, before the first connection has it.
   */
  default Broadcast broadcast(String path, String text) {
    return new Broadcast(sendToAll(path, text), 0);
  }

  /** As {@link #broadcast(String, String)}, with a binary frame. */
  default Broadcast broadcast(String path, byte[] data) {
    return new Broadcast(sendToAll(path, data), 0);
  }
}
