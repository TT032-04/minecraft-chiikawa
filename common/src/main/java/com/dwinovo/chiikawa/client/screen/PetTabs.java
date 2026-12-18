package com.dwinovo.chiikawa.client.screen;

import com.dwinovo.chiikawa.client.ui.mc.GuiSurface;
import com.dwinovo.chiikawa.client.ui.mc.UiButton;
import com.dwinovo.chiikawa.menu.PetBackpackMenu;
import com.dwinovo.chiikawa.ui.Rect;
import com.dwinovo.chiikawa.ui.Ui;
import com.dwinovo.chiikawa.ui.UiTheme;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.network.chat.Component;

/**
 * The pet screen's two tabs, bag and equipment, as bookmarks on the panel's left edge beside the pet's hand: a small tab
 * for each, standing out past the edge, the one that is open as far out as it goes and joined to the panel, the other tucked
 * back. A bookmark says its name in words, set upright along the tab and reading upwards like the spine of a book, because
 * a bookmark has only the room of the window's margin across and the longest language's word is far wider than that, but
 * a tab is tall enough to carry it; a word that is still too long for the tab is drawn smaller to fit and never cut.
 *
 * <p>Drawn in two parts, because a bookmark is half behind the page: {@link #drawBehind} before the panel is drawn, so the
 * panel covers the end of every tab that is under it, and {@link #drawFront} after, which opens the panel's edge to the tab
 * that is open and puts the words on them. Where the tabs are is {@link PetScreenLayout#tab}; pressing them is the
 * screen's, with the buttons made here.
 */
final class PetTabs {
    /** How much of a tab is under the panel, which covers it. */
    private static final int HIDDEN = 4;

    /** The air kept clear of a word at each end of its tab. */
    private static final int TEXT_AIR = 3;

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
     * are one piece of paper, and each tab's name along it.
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
            // Inside the lines the tab has, which are two on its outer side, the name in the middle of what is left.
            int room = shown.width() - setback - 2;
            drawUpwards(surface, names.get(tab), shown.x() + setback + 2 + room / 2, shown.y() + shown.height() / 2,
                shown.height() - 2 * TEXT_AIR, tab == open ? UiTheme.TEXT : UiTheme.TEXT_MUTED);
        }
    }

    /**
     * Draws a word standing along a tab, reading upwards, with the middle of it at {@code centerX}, {@code centerY}. A word
     * longer than {@code length} is drawn smaller, as much as it needs, so that no language has its tab's name cut.
     */
    private static void drawUpwards(GuiSurface surface, String text, int centerX, int centerY, int length, int argb) {
        int width = surface.textWidth(text);
        float scale = width > length ? (float) length / width : 1.0F;
        PoseStack pose = surface.graphics().pose();
        pose.pushPose();
        pose.translate(centerX, centerY, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(-90.0F));
        pose.scale(scale, scale, 1.0F);
        surface.graphics().drawString(surface.font(), text, -width / 2, -surface.lineHeight() / 2, argb, false);
        pose.popPose();
    }

    private static int openTab(PetBackpackMenu menu) {
        return menu.onEquipmentTab() ? PetBackpackMenu.TAB_EQUIPMENT : PetBackpackMenu.TAB_BAG;
    }
}
