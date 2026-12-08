// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;

/** Carried by a message that left by an error output: which node, what went wrong, when. */
public record ErrorRecord(String nodeId, String nodeName, String what, boolean crash, Instant at) {}
