// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * A message waiting in a node's inbox, as {@link NodeHost#inbox()} shows it. Read-only: the payload
 * is the waiting message's own and must not be changed. Take it with {@link NodeHost#take(String)}
 * to handle it.
 *
 * @param payload only to be read: the message still waits. A change is refused with an exception,
 *     and the waiting message stays as it came. Unless the node catches the exception, the message
 *     in hand leaves by the error output. To change it, take the message, or copy the payload
 *     ({@code deepCopy})
 * @param arrivedAt when it arrived in the inbox
 * @param arrivalSeq its place in the inbox's arrival order, as {@link Message#arrivalSeq}: a lower
 *     number arrived earlier
 * @param notYet true if a handler handed it back: not offered again until its recall time (an
 *     arrival does not recall it), though a handler call can take it
 */
public record WaitingMessage(
    String id,
    String traceId,
    Instant arrivedAt,
    long arrivalSeq,
    int priority,
    Set<String> tags,
    JsonNode payload,
    boolean notYet) {}
