// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The data of an attachment was read from a message's history after a later node removed the
 * attachment from the message: the history keeps its description (name, content type, size,
 * checksum and the node that removed it), not its data, so that removing an attachment releases its
 * memory. Unchecked, so a node that does not expect it lets the message go to its error output with
 * these words; test {@link Attachment#kept()} first where an attachment from history is optional,
 * without catching anything.
 *
 * @since 0.8
 */
public final class AttachmentNotKept extends RuntimeException {
  private final transient Attachment attachment;

  public AttachmentNotKept(Attachment attachment) {
    super(words(attachment));
    this.attachment = attachment;
  }

  /** The attachment's description (its data is not kept). */
  public Attachment attachment() {
    return attachment;
  }

  static String words(Attachment a) {
    String by =
        a.removedBy() == null || a.removedBy().isBlank()
            ? ""
            : "'"
                + a.removedBy()
                + (a.replaced()
                    ? "' replaced it with new content, and "
                    : "' removed it from the message, and ");
    return "The data of attachment '"
        + a.name()
        + "' ("
        + a.contentType()
        + ", "
        + size(a.size())
        + ") is no longer kept: "
        + by
        + "the message's history keeps only its description";
  }

  static String size(long bytes) {
    if (bytes >= 10L << 20) return (bytes >> 20) + " MiB";
    if (bytes >= 1L << 20)
      return String.format(java.util.Locale.ROOT, "%.1f MiB", bytes / (double) (1L << 20));
    if (bytes >= 1L << 10) return (bytes >> 10) + " KiB";
    return bytes + " bytes";
  }
}
