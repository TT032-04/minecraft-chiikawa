package com.dwinovo.chiikawa.client.screen;

import com.dwinovo.chiikawa.menu.PetBackpackMenu;
import com.dwinovo.chiikawa.ui.Rect;
import com.dwinovo.chiikawa.ui.UiStyle;
import com.dwinovo.chiikawa.ui.widget.Chip;
import com.dwinovo.chiikawa.ui.widget.Segments;
import com.dwinovo.chiikawa.ui.widget.Switch;

/**
 * Where everything on the pet screen is, and the room the words on it have, which the screen is laid out by and the labels
 * of every language are measured against, see {@code PetScreenLabelsTest}. The pet's picture rises over the panel's top edge,
 * so what has to fit the window is the panel and that, see {@code ScreenFitTest}. Every position is from the panel's top-left
 * corner. Nothing here needs the game, so a test can ask.
 *
 * <p>Where the slots are is the menu's to say, {@link PetBackpackMenu}; the card the pet's own are in, the lines on it and the
 * row under the player's hotbar are here, and drawn round them.
 */
public final class PetScreenLayout {
    public static final int PANEL_W = 300;
    public static final int PANEL_H = 184;
    /** How far the pet's picture rises above the panel's top edge: the tallest of the pets, ears and all. */
    public static final int RISE = 24;

    // ---- the banner ---------------------------------------------------------------

    /** How tall the banner is, its line along the bottom included: the slots start under it. */
    public static final int BANNER_H = 70;
    /** Where the banner's contents end on the right. */
    public static final int RIGHT = 290;
    /** Where the pet's name, its job and its licence start. */
    public static final int TEXT_X = 94;
    /** The top of the banner's first row: the name, the chips and the badges. */
    public static final int ROW_Y = 7;
    public static final int HEARTS_Y = 30;
    /** The top of the row of drumsticks under the hearts, which is as wide as they are and ends above the bubble. */
    public static final int HUNGER_Y = HEARTS_Y + 8;
    /** The pet's picture: a box over the banner's left end and the air above it, and what a click in it is not a drop of. */
    public static final Rect MODEL = new Rect(11, -RISE, 73, RISE + 67);
    /** Where the pet stands, and how big it is: the tallest of the pets, ears and all, still fits under {@link #RISE}. */
    public static final int FLOOR_Y = 65;
    public static final int MODEL_SCALE = 76;
    /** The faint shadow the pet stands in. */
    public static final Rect SHADOW = new Rect(23, FLOOR_Y - 2, 48, 5);
    /** The pet's three orders, as one control under the money. */
    public static final Rect ORDERS = new Rect(RIGHT - 112, 27, 112, Segments.HEIGHT);
    public static final int BUBBLE_X = 96;
    public static final int BUBBLE_Y = 47;
    public static final int BUBBLE_H = Chip.HEIGHT;
    /** How wide the badge for a present is, and so how much the bubble gives up to it. */
    public static final int GIFT_W = 56;
    public static final int GIFT_Y = BUBBLE_Y;

    /** @return where the bubble goes: the whole of the banner's width, or less the present's badge when there is one */
    public static Rect bubble(boolean gift) {
        int right = gift ? RIGHT - GIFT_W - UiStyle.GAP : RIGHT;
        return new Rect(BUBBLE_X, BUBBLE_Y, right - BUBBLE_X, BUBBLE_H);
    }

    // ---- what the words may take --------------------------------------------------

    /** How wide a pet's name may be at the size of the rest of the font: a longer name is drawn smaller or cut. */
    public static final int NAME_ROOM = 64;
    /** The words on the job's chip and the licence's. */
    public static final int JOB_ROOM = 44;
    public static final int RANK_ROOM = 32;
    /** The words on the badge for a present. */
    public static final int GIFT_ROOM = GIFT_W - Chip.overhead();
    /** The longest count of a slip, "180/300". */
    public static final int COUNT_ROOM = 42;
    /** What a pet is at, beside the slip's picture, its bar and its count in the whole bubble. */
    public static final int ACTIVITY_ROOM = bubble(false).width() - 2 * SpeechRow.AIR
        - (SpeechRow.AIR + SpeechRow.ICON + SpeechRow.AIR + SpeechRow.LEAST_BAR + SpeechRow.AIR + COUNT_ROOM);
    /** What it says it is short of, beside its picture in the bubble that has a present beside it. */
    public static final int REASON_ROOM = bubble(true).width() - 2 * SpeechRow.AIR - SpeechRow.AIR - SpeechRow.ICON;
    /** The names of the orders in the control, which the cells of are as wide as their words. */
    public static final int ORDERS_ROOM = ORDERS.width();

    // ---- the pet's card -----------------------------------------------------------

    /**
     * The card the pet's own slots are in: on the bag tab the hand and the fifteen, then a line across it, then the bag and
     * the bag's ten; on the equipment tab what the pet wears. The two tabs are bookmarks on the panel's left edge, beside the hand.
     */
    public static final Rect PET_CARD = new Rect(4, 74, 120, 102);

    // ---- the two tabs, as bookmarks -----------------------------------------------

    /** How far a bookmark tab stands out past the panel's left edge, which is as much as the smallest window has room for. */
    public static final int TAB_REACH = 12;
    /**
     * What a tab takes up down its length for each letter of its name, and the air kept at each end of it. A tab has no
     * more room across than the window's margin, which is less than the width of two letters, so its name is set upright
     * one letter under the other, and a tab is as tall as its own name wants.
     */
    public static final int TAB_PITCH = 8;
    public static final int TAB_PAD = 4;
    /** How tall a tab is that has the three letters of a usual name, which is as tall as {@link #tab(int)} makes both. */
    public static final int TAB_H = tabHeight(3);
    /** The air between two tabs. */
    public static final int TAB_GAP = 2;
    /** How much less of a tab that is not open stands out: it is tucked back, so the open one is the one that is nearer. */
    public static final int TAB_SETBACK = 2;
    /**
     * The top of the first tab. The two are centred on the pet's hand, whose slot they stand beside, so a tab is never
     * further from it than the other.
     */
    public static final int TAB_TOP = PetBackpackMenu.MAINHAND_Y - 1 + UiStyle.SLOT / 2 - TAB_H - TAB_GAP / 2;

    /**
     * @param tab {@link PetBackpackMenu#TAB_BAG} or {@link PetBackpackMenu#TAB_EQUIPMENT}
     * @return where the tab shows, outside the panel's left edge (so its x is negative), the part of it that is pressed
     */
    public static Rect tab(int tab) {
        return new Rect(-TAB_REACH, TAB_TOP + tab * (TAB_H + TAB_GAP), TAB_REACH, TAB_H);
    }

    /**
     * @param letters how many letters a tab's name has
     * @return how tall a tab is that has a name of that many: a row for each, and the air at both ends
     */
    public static int tabHeight(int letters) {
        return Math.max(1, letters) * TAB_PITCH + 2 * TAB_PAD;
    }

    /**
     * Where the two tabs show when each is as tall as its own name wants. They stand one over the other, centred as a pair
     * on the pet's hand, and kept under the banner and above the panel's bottom edge when the names are long.
     *
     * @param bagLetters how many letters the bag tab's name has
     * @param equipmentLetters how many letters the equipment tab's name has
     * @return the bag tab's place and the equipment tab's, in the order of {@link PetBackpackMenu#TAB_BAG} and
     *     {@link PetBackpackMenu#TAB_EQUIPMENT}; the part of each that is pressed, outside the panel's left edge
     */
    public static Rect[] tabs(int... letters) {
        int total = TAB_GAP * (letters.length - 1);
        for (int count : letters) {
            total += tabHeight(count);
        }
        int handMiddle = PetBackpackMenu.MAINHAND_Y - 1 + UiStyle.SLOT / 2;
        int top = Math.min(Math.max(handMiddle - total / 2, BANNER_H), PANEL_H - total);
        Rect[] placed = new Rect[letters.length];
        for (int tab = 0; tab < letters.length; tab++) {
            int height = tabHeight(letters[tab]);
            placed[tab] = new Rect(-TAB_REACH, top, TAB_REACH, height);
            top += height + TAB_GAP;
        }
        return placed;
    }

    // ---- the two tabs, with their names across them -------------------------------

    /** How tall a tab is that has its name across it, and the air kept at each side of the name inside it. */
    public static final int TAB_ROW_H = 18;
    public static final int TAB_PAD_X = 4;
    /** The width of the pink line on the inner side of the tab that is open. */
    public static final int TAB_MARK = 1;

    /**
     * @param textWidth how wide a tab's name is
     * @return how wide a tab is that has the name across it: the name and the air at both sides of it, the pink line, the two
     *     lines on the tab's outer side, and the setback of a tab that is not open, so the name is whole in either
     */
    public static int tabWidth(int textWidth) {
        return textWidth + 2 * TAB_PAD_X + TAB_MARK + 2 + TAB_SETBACK;
    }

    /** @return how far the wider of the two tabs stands out past the panel's left edge, when each has its name across it */
    public static int acrossReach(int... textWidths) {
        int reach = 0;
        for (int width : textWidths) {
            reach = Math.max(reach, tabWidth(width));
        }
        return reach;
    }

    /**
     * @return whether a window this wide has room for the panel and, on its left, tabs with their names across them, with the
     *     margin kept at both sides: a window as small as the game picks a scale for has room for a tab 12 wide and no more
     */
    public static boolean fitsAcross(int windowWidth, int... textWidths) {
        return acrossReach(textWidths) <= windowWidth - PANEL_W - 2 * PanelFit.MARGIN;
    }

    /**
     * Where the two tabs show when each is as wide as its own name wants, one over the other and each ending at the panel's
     * left edge, centred as a pair on the pet's hand. They are outside the panel, so no slot is under them.
     *
     * @return the bag tab's place and the equipment tab's, in the order of {@link PetBackpackMenu#TAB_BAG} and
     *     {@link PetBackpackMenu#TAB_EQUIPMENT}; the part of each that is pressed
     */
    public static Rect[] tabsAcross(int... textWidths) {
        int count = textWidths.length;
        int total = count * TAB_ROW_H + (count - 1) * TAB_GAP;
        int handMiddle = PetBackpackMenu.MAINHAND_Y - 1 + UiStyle.SLOT / 2;
        int top = Math.min(Math.max(handMiddle - total / 2, BANNER_H), PANEL_H - total);
        Rect[] placed = new Rect[count];
        for (int tab = 0; tab < count; tab++) {
            int width = tabWidth(textWidths[tab]);
            placed[tab] = new Rect(-width, top + tab * (TAB_ROW_H + TAB_GAP), width, TAB_ROW_H);
        }
        return placed;
    }

    public static final int CARD_DIVIDER_Y = 133;

    // ---- the auto-pickup row ------------------------------------------------------

    /** Under the player's hotbar, as wide as the slots above it, down to the pet's card's bottom edge. */
    public static final Rect PICK_UP_ROW = new Rect(PetBackpackMenu.PLAYER_INV_X - 1,
        PetBackpackMenu.HOTBAR_Y - 1 + PetBackpackMenu.SLOT_PITCH, 9 * PetBackpackMenu.SLOT_PITCH,
        PET_CARD.bottom() - (PetBackpackMenu.HOTBAR_Y - 1 + PetBackpackMenu.SLOT_PITCH));
    /** Where the row's name starts, beside its picture. */
    public static final int PICK_UP_TEXT_X = PICK_UP_ROW.x() + UiStyle.ICON + UiStyle.GAP;
    /** How wide the name may be: the room up to the switch, and the air before that. */
    public static final int PICK_UP_ROOM = PICK_UP_ROW.right() - Switch.WIDTH - UiStyle.GAP - PICK_UP_TEXT_X;

    private PetScreenLayout() {
    }

    /** @return the x of the panel's left edge in a window this wide: the panel and the tabs on its left, in the middle of it */
    public static int left(int windowWidth) {
        return (windowWidth - PANEL_W - TAB_REACH) / 2 + TAB_REACH;
    }

    /**
     * @param reach how far the tabs stand out past the panel's left edge
     * @return the x of the panel's left edge in a window this wide: the panel and its tabs, in the middle of it
     */
    public static int left(int windowWidth, int reach) {
        return (windowWidth - PANEL_W - reach) / 2 + reach;
    }

    /** @return the y of the panel's top edge in a window this high: the panel and the pet over it, in the middle of it */
    public static int top(int windowHeight) {
        return (windowHeight - PANEL_H - RISE) / 2 + RISE;
    }
}
