// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The server's limits as they apply to this node ({@code host.limits()}), for refusing early, in
 * words, rather than building something the server will refuse later. Since Node API 0.11.
 *
 * <p><b>How a node uses them.</b> A node that turns a small input into a large value (it parses a
 * JSON answer, a file of lines, a CSV or XML document, a result set) compares its estimate of the
 * value ({@link MemoryEstimate}) with {@link #largestPayload} <em>before</em> building it. If the
 * estimate is larger, it does not build the value: it refuses by its error output, in words that
 * give both sizes in MB and what to change, for example "The answer would take about 54 MB once
 * parsed; this server takes messages up to 31 MB on this output. Ask for less (a page, a filter),
 * or give the server more memory." It never silently changes the shape of what it sends: a flow
 * that gets JSON on a large server and text on a small one works on the desk and breaks on the
 * device. A node may offer the other shape as an explicit option of its own ("If the answer is too
 * large to parse: send it as text / fail"), with fail as the default.
 *
 * <p><b>The figure moves.</b> It follows the server's memory, the number of deployed nodes, whether
 * stores exist, and how the output is wired; it is worked out again after every deploy. Ask for it
 * when it is needed, never keep or hard-code it.
 */
public interface NodeLimits {
  /**
   * The largest message, by {@link MemoryEstimate}'s measure of its payload on the heap, that a send
   * on {@code output} can make and still be taken whole by every node it goes to: the server's
   * whole-message ceiling for inboxes, divided by the copies the send makes (each node wired to the
   * output that counts its inbox in memory gets its own copy). A limit known in advance, not a
   * promise of room now: a send within it can still meet full inboxes, and is then refused or waits
   * as any send does. It is about the payload's size: the message also carries its history and
   * tags, so leave a little room below it. A message near it can make the busiest inboxes stop
   * taking messages for a moment while it is handled.
   *
   * @param output the name of one of the node's outputs; an output that is not wired (or a name the
   *     node does not have) gives the ceiling for one copy
   * @return bytes; {@link Long#MAX_VALUE} on a host without a server (nothing is counted)
   */
  long largestPayload(String output);

  /** No limits: for hosts without a server. */
  NodeLimits NONE = output -> Long.MAX_VALUE;
}
