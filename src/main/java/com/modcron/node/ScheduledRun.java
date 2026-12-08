// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;

/**
 * One tick of a schedule: when it was meant to run ({@code scheduledAt}) and when it started
 * ({@code startedAt}).
 */
public record ScheduledRun(Instant scheduledAt, Instant startedAt) {}
