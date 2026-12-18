package com.dwinovo.chiikawa.client.screen;

import com.dwinovo.chiikawa.client.ui.mc.GuiSurface;
import com.dwinovo.chiikawa.client.ui.mc.UiButton;
import com.dwinovo.chiikawa.menu.PetBackpackMenu;
import com.dwinovo.chiikawa.ui.Rect;
import com.dwinovo.chiikawa.ui.Ui;
import com.dwinovo.chiikawa.ui.UiTheme;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.network.chat.Component;

/**
 * The pet screen's two tabs, bag and equipment, as bookmarks on the panel's left edge beside the pet's hand: a small tab
 * for each, standing out past the edge, the one that is open as far out as it goes and joined to the panel, the other tucked
 * back. A bookmark says its name in words, upright and not turned, one letter under the other, because a bookmark has only
 * the room of the window's margin across, which is less than two letters wide, but a tab can be as tall as its name wants:
 * each tab is as tall as its own name is long, and the tab that is drawn, the tab that is pressed and the tab's outline
 * are one rectangle. A letter wider than the tab's room is drawn smaller to fit and never cut.
 *
 * <p>Drawn in two parts, because a bookmark is half behind the page: {@link #drawBehind} before the panel is drawn, so the
 * panel covers the end of every tab that is under it, and {@link #drawFront} after, which opens the panel's edge to the tab
 * that is open and puts the words on them. Where the tabs are is {@link PetScreenLayout#tab}; pressing them is the
 * screen's, with the buttons made here.
 */
final class PetTabs {
    /** How much of a tab is under the panel, which covers it. */
    private static final int HIDDEN = 4;

    /** The width of the pink line on the inner side of the tab that is open. */
    private static final int MARK = 1;
    /** The name of a tab that is not open: ink that has paled, but still has four and a half times the paper's brightness. */
    private static final int SHUT_TEXT = 0xFF7A5F48;

    /** @return where each tab shows on a screen whose panel is at {@code left}, {@code top}, each as tall as its own name */
    static Rect[] areas(List<String> names, int left, int top) {
        Rect[] places = PetScreenLayout.tabs(letters(names.get(PetBackpackMenu.TAB_BAG)),
            letters(names.get(PetBackpackMenu.TAB_EQUIPMENT)));
        for (int tab = 0; tab < places.length; tab++) {
            places[tab] = places[tab].offset(left, top);
        }
        return places;
    }

    /** @return how many letters a name has, counting each of a character that takes two as one */
    private static int letters(String name) {
        return (int) name.codePoints().count();
    }

    /** @return a button over each tab, in the order of the tabs, that opens the tab pressed */
    static List<UiButton> buttons(int left, int top, IntConsumer open) {
        List<String> names = BackpackPage.tabNames();
        Rect[] places = areas(names, left, top);
        List<UiButton> buttons = new ArrayList<>(names.size());
        for (int tab = 0; tab < names.size(); tab++) {
            int pressed = tab;
            buttons.add(UiButton.over(places[tab], Component.literal(names.get(tab)), () -> open.accept(pressed)));
        }
        return buttons;
    }

    /** The tabs' bodies: drawn before the panel, which is drawn over the end of each. */
    void drawBehind(GuiSurface surface, int left, int top, PetBackpackMenu menu, int mouseX, int mouseY) {
        int open = openTab(menu);
        Rect[] places = areas(BackpackPage.tabNames(), left, top);
        for (int tab = 0; tab < 2; tab++) {
            Rect shown = places[tab];
            int setback = tab == open ? 0 : PetScreenLayout.TAB_SETBACK;
            int fill = tab == open ? UiTheme.PANEL : shown.contains(mouseX, mouseY) ? UiTheme.ACCENT_PALE : UiTheme.SURFACE;
            Ui.sticker(surface, shown.x() + setback, shown.y(), shown.width() - setback + HIDDEN, shown.height(),
                Ui.CARD_RADIUS, fill);
        }
    }

    /**
     * What goes on the panel and the tabs once the panel is drawn: its edge opened to the tab that is open, so that the two
     * are one piece of paper, and each tab's name along it.
     */
    void drawFront(GuiSurface surface, int left, int top, PetBackpackMenu menu) {
        int open = openTab(menu);
        List<String> names = BackpackPage.tabNames();
        Rect[] places = areas(names, left, top);
        Rect opened = places[open];
        // The panel's line and the white inside it, over the tab's height less the tab's own lines.
        surface.fillRect(left, opened.y() + 1, 2, opened.height() - 2, UiTheme.PANEL);
        surface.fillRect(left, opened.y() + 1, 2, 1, UiTheme.HIGHLIGHT);
        surface.fillRect(left, opened.bottom() - 2, 2, 1, UiTheme.HIGHLIGHT);
        for (int tab = 0; tab < 2; tab++) {
            Rect shown = places[tab];
            boolean isOpen = tab == open;
            int setback = isOpen ? 0 : PetScreenLayout.TAB_SETBACK;
            // Inside the lines the tab has, which are two on its outer side: the open tab has a pink line there, and its
            // name goes in the middle of what is left.
            int inner = shown.x() + setback + 2;
            int mark = isOpen ? MARK : 0;
            if (isOpen) {
                surface.fillRect(inner, shown.y() + 3, MARK, shown.height() - 6, UiTheme.ACCENT);
            }
            int room = shown.width() - setback - 2 - mark;
            drawUpright(surface, names.get(tab), inner + mark + room / 2, shown.y(), shown.height(), room,
                isOpen ? UiTheme.TEXT : SHUT_TEXT);
        }
    }

    /**
     * Draws a name upright, one letter under the other and each in the middle of {@code centerX}, in the middle of a tab
     * that starts at {@code tabTop} and is {@code tabHeight} tall. A letter wider than {@code room} is drawn smaller.
     */
    private static void drawUpright(GuiSurface surface, String text, int centerX, int tabTop, int tabHeight, int room,
        int argb) {
        int[] letters = text.codePoints().toArray();
        int y = tabTop + (tabHeight - letters.length * PetScreenLayout.TAB_PITCH) / 2;
        for (int letter : letters) {
            String shown = new String(Character.toChars(letter));
            int width = surface.textWidth(shown);
            float scale = width > room ? (float) room / width : 1.0F;
            PoseStack pose = surface.graphics().pose();
            pose.pushPose();
            pose.translate(centerX, y, 0.0F);
            pose.scale(scale, scale, 1.0F);
            surface.graphics().drawString(surface.font(), shown, -width / 2, 0, argb, false);
            pose.popPose();
            y += PetScreenLayout.TAB_PITCH;
        }
    }

    private static int openTab(PetBackpackMenu menu) {
        return menu.onEquipmentTab() ? PetBackpackMenu.TAB_EQUIPMENT : PetBackpackMenu.TAB_BAG;
    }
}
