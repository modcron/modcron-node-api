// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** Who a node is: ids and names of the node, its flow and its namespace. */
public record NodeInfo(
    String id,
    String name,
    String typeId,
    String flowId,
    String flowName,
    String namespaceId,
    String namespaceName) {}
