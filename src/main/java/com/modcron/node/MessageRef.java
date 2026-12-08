// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** Names a message: its own id and its trace id. Used for the sources of a message. */
public record MessageRef(String id, String traceId) {}
