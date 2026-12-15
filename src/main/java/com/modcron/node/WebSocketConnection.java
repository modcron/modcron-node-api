// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;
import java.util.Map;

/**
 * One open WebSocket connection, given to a trigger's {@link WebSocketHandler}. A processing node
 * refers to a connection by its {@link #id()} through {@link NodeHost#webSockets()}.
 */
public interface WebSocketConnection {
  /** Unique within the server for as long as the server runs. */
  String id();

  /**
   * The path it was accepted on (relative to the namespace, as given to {@link
   * WebSocketSource#listen}), or the URL of a connection made with {@link WebSocketSource#connect}.
   */
  String path();

  /** The query parameters of the opening request; empty for a connection made out. */
  Map<String, String> query();

  /** The headers of the opening request, names in lower case; empty for a connection made out. */
  Map<String, List<String>> headers();

  boolean isOpen();

  /**
   * Sends a text frame. On a server's own WebSocket connections the frame is queued and goes out in
   * order, without waiting for the client to read; a client that falls too far behind is closed
   * (1013). False if the connection is closed, or was closed for that.
   */
  boolean send(String text);

  /** Sends a binary frame (the bytes are copied). False if closed or the send failed. */
  boolean send(byte[] data);

  /**
   * Closes the connection normally. It returns at once; frames sent before it still go out first,
   * in order, then the close (since Node API 0.16). That wait is bounded at 2 s: past it the
   * connection is closed anyway and the node's log says how many frames were not sent. After the
   * close, {@link #send} returns false.
   */
  void close();

  /**
   * Closes the connection with a close code and reason for the other side (since 0.3, so
   * WebSocket In can tell a client the flow is busy with 1013). The code must be 1000 (normal),
   * 1013 (try again later) or one of 3000 to 4999, not 4013 (this server's own refusal); the reason
   * is cut to 123 UTF-8 bytes. 1013 is a server's code: on a connection made with {@link
   * WebSocketSource#connect} it goes as 1000 with the reason. A server older than 0.3 closes
   * normally. The connection is released exactly as by {@link #close()}.
   *
   * @throws IllegalArgumentException for any other code
   */
  default void close(int code, String reason) {
    closeReason(code, reason);
    close();
  }

  /**
   * The reason to send with a close of {@code code}: checked as {@link #close(int, String)} says,
   * cut to 123 UTF-8 bytes (whole characters), never null.
   *
   * @throws IllegalArgumentException for a code not allowed
   */
  static String closeReason(int code, String reason) {
    if (code != 1000 && code != 1013 && (code < 3000 || code > 4999))
      throw new IllegalArgumentException(
          "A WebSocket close code must be 1000, 1013 or 3000 to 4999, not " + code);
    if (code == WebSocketHandler.REFUSED_BY_SERVER)
      throw new IllegalArgumentException(
          "4013 is this server's own refusal (WebSocketHandler.REFUSED_BY_SERVER): use another"
              + " code");
    if (reason == null) return "";
    if (reason.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 123) return reason;
    StringBuilder b = new StringBuilder();
    int bytes = 0;
    for (int i = 0; i < reason.length(); ) {
      int cp = reason.codePointAt(i);
      int n =
          new String(Character.toChars(cp))
              .getBytes(java.nio.charset.StandardCharsets.UTF_8)
              .length;
      if (bytes + n > 123) break;
      b.appendCodePoint(cp);
      bytes += n;
      i += Character.charCount(cp);
    }
    return b.toString();
  }
}
