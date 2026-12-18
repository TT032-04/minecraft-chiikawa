package com.dwinovo.chiikawa.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.menu.PetBackpackMenu;
import com.dwinovo.chiikawa.ui.Rect;
import com.dwinovo.chiikawa.ui.UiStyle;
import org.junit.jupiter.api.Test;

/** With their names across them, each tab is as wide as its own name, and the window has room for the panel and the tabs. */
class PetTabsAcrossTest {
    private static boolean overlap(Rect first, Rect second) {
        return first.x() < second.right() && second.x() < first.right()
            && first.y() < second.bottom() && second.y() < first.bottom();
    }

    @Test
    void aWiderNameMakesAWiderTab() {
        for (int width = 1; width < 60; width++) {
            assertTrue(PetScreenLayout.tabWidth(width + 1) > PetScreenLayout.tabWidth(width), "no wider for " + (width + 1));
        }
        assertTrue(PetScreenLayout.tabWidth(18) > 18, "the name has no air round it");
    }

    @Test
    void eachTabIsAsWideAsItsOwnNameAndEndsAtThePanelsEdgeOneOverTheOther() {
        Rect[] tabs = PetScreenLayout.tabsAcross(18, 26);
        Rect bag = tabs[PetBackpackMenu.TAB_BAG];
        Rect equipment = tabs[PetBackpackMenu.TAB_EQUIPMENT];
        Rect hand = new Rect(PetBackpackMenu.MAINHAND_X - 1, PetBackpackMenu.MAINHAND_Y - 1, UiStyle.SLOT, UiStyle.SLOT);

        assertEquals(PetScreenLayout.tabWidth(18), bag.width());
        assertEquals(PetScreenLayout.tabWidth(26), equipment.width());
        assertEquals(0, bag.right(), "the bag tab leaves the panel's edge");
        assertEquals(0, equipment.right(), "the equipment tab leaves the panel's edge");
        assertEquals(bag.bottom() + PetScreenLayout.TAB_GAP, equipment.y(), "the tabs are not one over the other");
        assertTrue(!overlap(bag, equipment), "the tabs run into each other");
        assertTrue(bag.y() <= hand.y() && equipment.bottom() >= hand.bottom(), "the tabs are not beside the hand");
        assertTrue(bag.y() >= PetScreenLayout.BANNER_H, "the tabs run up the banner's edge");
        assertTrue(equipment.bottom() <= PetScreenLayout.PANEL_H, "the tabs run past the panel's bottom");
        assertTrue(!overlap(bag, PetScreenLayout.PET_CARD) && !overlap(equipment, PetScreenLayout.PET_CARD),
            "a tab is over the pet's slots");
    }

    @Test
    void theSmallestWindowHasNoRoomForTheNamesAcrossAndALargerOneHas() {
        assertFalse(PetScreenLayout.fitsAcross(PanelFit.SMALLEST_WIDTH, 18, 18));
        assertTrue(PetScreenLayout.fitsAcross(2 * PanelFit.SMALLEST_WIDTH, 26, 26));
    }

    @Test
    void whereverTheNamesFitAcrossThePanelAndItsTabsSitInTheMiddleWithTheMarginKept() {
        for (int width = PanelFit.SMALLEST_WIDTH; width <= 3 * PanelFit.SMALLEST_WIDTH; width++) {
            if (!PetScreenLayout.fitsAcross(width, 18, 26)) {
                continue;
            }
            int reach = PetScreenLayout.acrossReach(18, 26);
            int left = PetScreenLayout.left(width, reach);
            int leftMargin = left - reach;
            int rightMargin = width - (left + PetScreenLayout.PANEL_W);

            assertTrue(leftMargin >= PanelFit.MARGIN, "the tabs start " + leftMargin + " from the left of a window " + width);
            assertTrue(rightMargin >= PanelFit.MARGIN, "the panel ends " + rightMargin + " from the right of " + width);
            assertTrue(Math.abs(leftMargin - rightMargin) <= 1, "the panel and its tabs are not in the middle of " + width);
        }
    }
}
