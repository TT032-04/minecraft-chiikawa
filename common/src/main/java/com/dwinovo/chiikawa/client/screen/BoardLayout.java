package com.dwinovo.chiikawa.client.screen;

import com.dwinovo.chiikawa.ui.UiStyle;

/**
 * How tall the labor board is, which the screen lays itself out by and {@code ScreenFitTest} asks of: a row for each slip shown,
 * and the board's level and its upgrade under them. A board that puts up more slips than fit the window shows as many as do and
 * scrolls the rest. Nothing here needs the game, so a test can ask.
 */
public final class BoardLayout {
    private BoardLayout() {
    }

    /** @return how tall the panel is with this many slips shown; a board with none keeps the room of one, for the line that says so */
    public static int panelHeight(int slips) {
        int rows = Math.max(1, slips);
        return UiStyle.TITLE_H + UiStyle.PAD
            + rows * UiStyle.ROW_H + (rows - 1) * UiStyle.GAP
            + UiStyle.GAP_SECTION + UiStyle.CONTROL_H + UiStyle.PAD;
    }

    /**
     * @param windowHeight how high the window is, in scaled pixels
     * @param slips how many slips the board has up
     * @return how many of them the panel shows at once: all of them when they fit, and otherwise as many as the window has room for
     */
    public static int visibleRows(int windowHeight, int slips) {
        // A panel's height is its fixed parts plus a row's pitch for each row, less the gap after the last: that is what is left over for rows to use.
        int other = panelHeight(1) - UiStyle.ROW_PITCH;
        return PanelFit.rows(windowHeight, other, UiStyle.ROW_PITCH, Math.max(1, slips));
    }
}
