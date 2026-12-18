package polaris.hotel.wiredofficial;

/**
 * One row of a wired context menu as the client gets it (AIR {@code WiredContextMenuItem}): the add-on's id as the
 * client knows the furni (sent back on a click, never 0), the final text and whether the row may be clicked.
 */
public record WiredContextMenuRow(int id, String text, boolean enabled) {}
