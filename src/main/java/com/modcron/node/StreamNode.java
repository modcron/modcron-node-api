// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The stream handler of a node type with stream inputs ({@link NodeType#streamInputs}), implemented
 * beside {@link ProcessNode}. Since Node API 0.6.
 *
 * <p>The engine calls {@link #onStream} once per stream reaching one of the node's stream inputs,
 * on that stream's own virtual thread: read until the end, write as you go. Many streams run
 * through one node at once, each with an instance of its own made from the node's config, started
 * with {@link ProcessNode#start} and stopped with {@link ProcessNode#stop}; it shares nothing with
 * the instance handling messages except what the type shares through context or a service.
 *
 * <p>Returning ends the node's part cleanly (what it did not read is dropped); throwing, or
 * {@link NodeError}, takes the whole stream down: every node on it is told (their reads and writes
 * throw {@link StreamFailed}), the stream's origin leaves this node's error output with the error,
 * and nothing downstream treats what it had as whole (a file being written is discarded). Each node
 * the stream passed then sends one message on its {@code ended} output: {@code {status, bytesIn,
 * bytesOut, durationMs, reason}}, status {@code ended}, {@code failed} or {@code stopped}.
 */
public interface StreamNode<C extends Record> {
  void onStream(StreamIn in, StreamOuts outs, StreamHost<C> host) throws Exception;
}
