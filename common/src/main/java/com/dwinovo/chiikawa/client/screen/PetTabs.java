package com.dwinovo.chiikawa.client.screen;

import com.dwinovo.chiikawa.client.ui.mc.GuiSurface;
import com.dwinovo.chiikawa.client.ui.mc.UiButton;
import com.dwinovo.chiikawa.menu.PetBackpackMenu;
import com.dwinovo.chiikawa.ui.PixelArt;
import com.dwinovo.chiikawa.ui.Rect;
import com.dwinovo.chiikawa.ui.Ui;
import com.dwinovo.chiikawa.ui.UiTheme;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.network.chat.Component;

/**
 * The pet screen's two tabs, bag and equipment, as bookmarks on the panel's left edge beside the pet's hand: a small tab
 * for each, standing out past the edge, the one that is open as far out as it goes and joined to the panel, the other tucked
 * back. A bookmark is a picture and not a word, because what a word needs is the width of the longest language's and a
 * bookmark has the room of the window's margin; the words are said when the cursor is on it, and to the narrator.
 *
 * <p>Drawn in two parts, because a bookmark is half behind the page: {@link #drawBehind} before the panel is drawn, so the
 * panel covers the end of every tab that is under it, and {@link #drawFront} after, which opens the panel's edge to the tab
 * that is open and puts the pictures on them. Where the tabs are is {@link PetScreenLayout#tab}; pressing them is the
 * screen's, with the buttons made here.
 */
final class PetTabs {
    /** The pictures' size: a tab's room inside its lines, less a pixel on each side. */
    private static final int ICON = 7;
    /** How much of a tab is under the panel, which covers it. */
    private static final int HIDDEN = 4;

    /** A bag, and a chestplate, in the order of {@link PetBackpackMenu#TAB_BAG} and {@link PetBackpackMenu#TAB_EQUIPMENT}. */
    private static final String[][] ICON_ROWS = {
        {
            "..XXX..",
            ".X...X.",
            "XXXXXXX",
            "XpppppX",
            "XpXXXpX",
            "XpppppX",
            ".XXXXX."},
        {
            "XX...XX",
            "XpXXXpX",
            "XpppppX",
            ".XpppX.",
            ".XpppX.",
            ".XpppX.",
            "..XXX.."}};
    /** The picture of the tab that is open, in pink, and of the one that is not, in paper. */
    private static final PixelArt[] OPEN_ART = {art(ICON_ROWS[0], 'p'), art(ICON_ROWS[1], 'p')};
    private static final PixelArt[] SHUT_ART = {art(ICON_ROWS[0], 'w'), art(ICON_ROWS[1], 'w')};

    private final HoverNotes notes;

    PetTabs(HoverNotes notes) {
        this.notes = notes;
    }

    private static PixelArt art(String[] rows, char fill) {
        String[] drawn = new String[rows.length];
        for (int row = 0; row < rows.length; row++) {
            drawn[row] = rows[row].replace('p', fill);
        }
        return new PixelArt(drawn);
    }

    /** @return where a tab shows on a screen whose panel is at {@code left}, {@code top}: the part of it that is pressed */
    static Rect area(int tab, int left, int top) {
        return PetScreenLayout.tab(tab).offset(left, top);
    }

    /** @return a button over each tab, in the order of the tabs, that opens the tab pressed */
    static List<UiButton> buttons(int left, int top, IntConsumer open) {
        List<String> names = BackpackPage.tabNames();
        List<UiButton> buttons = new ArrayList<>(names.size());
        for (int tab = 0; tab < names.size(); tab++) {
            int pressed = tab;
            buttons.add(UiButton.over(area(tab, left, top), Component.literal(names.get(tab)), () -> open.accept(pressed)));
        }
        return buttons;
    }

    /** The tabs' bodies: drawn before the panel, which is drawn over the end of each. */
    void drawBehind(GuiSurface surface, int left, int top, PetBackpackMenu menu, int mouseX, int mouseY) {
        int open = openTab(menu);
        for (int tab = 0; tab < 2; tab++) {
            Rect shown = area(tab, left, top);
            int setback = tab == open ? 0 : PetScreenLayout.TAB_SETBACK;
            int fill = tab == open ? UiTheme.PANEL : shown.contains(mouseX, mouseY) ? UiTheme.ACCENT_PALE : UiTheme.SURFACE;
            Ui.sticker(surface, shown.x() + setback, shown.y(), shown.width() - setback + HIDDEN, shown.height(),
                Ui.CARD_RADIUS, fill);
        }
    }

    /**
     * What goes on the panel and the tabs once the panel is drawn: its edge opened to the tab that is open, so that the two
     * are one piece of paper, the pictures, and what each tab says under the cursor.
     */
    void drawFront(GuiSurface surface, int left, int top, PetBackpackMenu menu) {
        int open = openTab(menu);
        List<String> names = BackpackPage.tabNames();
        Rect opened = area(open, left, top);
        // The panel's line and the white inside it, over the tab's height less the tab's own lines.
        surface.fillRect(left, opened.y() + 1, 2, opened.height() - 2, UiTheme.PANEL);
        surface.fillRect(left, opened.y() + 1, 2, 1, UiTheme.HIGHLIGHT);
        surface.fillRect(left, opened.bottom() - 2, 2, 1, UiTheme.HIGHLIGHT);
        for (int tab = 0; tab < 2; tab++) {
            Rect shown = area(tab, left, top);
            int setback = tab == open ? 0 : PetScreenLayout.TAB_SETBACK;
            // Inside the lines the tab has, which are two on its outer side, the picture in the middle of what is left.
            int room = shown.width() - setback - 2;
            PixelArt art = tab == open ? OPEN_ART[tab] : SHUT_ART[tab];
            art.draw(surface, shown.x() + setback + 2 + (room - ICON) / 2,
                shown.y() + (shown.height() - ICON) / 2);
            notes.add(shown, List.of(names.get(tab)));
        }
    }

    private static int openTab(PetBackpackMenu menu) {
        return menu.onEquipmentTab() ? PetBackpackMenu.TAB_EQUIPMENT : PetBackpackMenu.TAB_BAG;
    }
}
