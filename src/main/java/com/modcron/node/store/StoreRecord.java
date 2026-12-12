// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.store;

import java.time.Instant;
import tools.jackson.databind.JsonNode;

/**
 * One record of a {@link Store} (since Node API 0.11).
 *
 * @param key its key
 * @param value its value (a copy)
 * @param updatedAt when it was last written
 * @param expiresAt when it is forgotten, or null for never
 * @param version its version: it changes at every write of the key and never repeats, so a later
 *     {@code put} or {@code delete} can name it ({@code ifVersion})
 */
public record StoreRecord(
    String key, JsonNode value, Instant updatedAt, Instant expiresAt, long version) {}
