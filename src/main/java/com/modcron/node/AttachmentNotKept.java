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

  /**
   * A size in the words the server uses for every size an operator reads: binary arithmetic,
   * spelled KB, MB and GB. Whole KB (rounded up) below a tenth of an MB, one decimal below 10, then
   * whole; the unit follows the figure as rounded.
   */
  static String size(long bytes) {
    if (bytes <= 0) return "0 bytes";
    long kb = 1L << 10, mb = 1L << 20, gb = 1L << 30;
    if (bytes * 10 < mb) return Math.max(1, (bytes + kb - 1) / kb) + " KB";
    long unit = Math.round(bytes / (double) mb) < 1024 ? mb : gb;
    long tenths = Math.round(bytes * 10.0 / unit);
    String figure =
        tenths >= 100
            ? Long.toString(Math.round(bytes / (double) unit))
            : (tenths / 10) + "." + (tenths % 10);
    return figure + (unit == mb ? " MB" : " GB");
  }
}
