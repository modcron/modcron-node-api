// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;

/** One output of a node: whether it is wired, and the nodes it reaches. */
public record OutputInfo(String name, boolean wired, List<TargetInfo> targets) {}
