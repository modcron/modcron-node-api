// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A node an output reaches.
 *
 * @param inboxDepth null means there is no inbox there; never reported as 0
 * @param accepting false if the target is disabled or failed
 */
public record TargetInfo(String nodeId, NodeStatus status, Integer inboxDepth, boolean accepting) {}
