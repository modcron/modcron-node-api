// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Thrown by {@link TriggerHost#emit} when the message cannot be taken in now: an inbox it would go
 * to is closed because the server holds as many message bytes as its memory allows. Nothing was
 * emitted. A trigger that answers a caller says so (HTTP In answers 503), and the caller may try
 * again later. A kind of {@link TriggerDisabled}, so a trigger written before it handles it the
 * same way.
 */
public class Overloaded extends TriggerDisabled {
  private static final long serialVersionUID = 1L;

  public Overloaded(String message) {
    super(message);
  }
}
