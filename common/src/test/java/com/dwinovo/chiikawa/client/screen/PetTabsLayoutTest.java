package com.dwinovo.chiikawa.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.menu.PetBackpackMenu;
import com.dwinovo.chiikawa.ui.Rect;
import com.dwinovo.chiikawa.ui.UiStyle;
import org.junit.jupiter.api.Test;

/** The bag and equipment tabs are bookmarks on the panel's left edge, beside the pet's hand, and the window has room for them. */
class PetTabsLayoutTest {
    private static boolean overlap(Rect first, Rect second) {
        return first.x() < second.right() && second.x() < first.right()
            && first.y() < second.bottom() && second.y() < first.bottom();
    }

    @Test
    void theTabsStandOutsideThePanelsLeftEdgeOneOverTheOther() {
        Rect bag = PetScreenLayout.tab(PetBackpackMenu.TAB_BAG);
        Rect equipment = PetScreenLayout.tab(PetBackpackMenu.TAB_EQUIPMENT);

        assertEquals(0, bag.right(), "the bag tab does not end at the panel's left edge");
        assertEquals(0, equipment.right(), "the equipment tab does not end at the panel's left edge");
        assertEquals(-PetScreenLayout.TAB_REACH, bag.x());
        assertEquals(bag.bottom() + PetScreenLayout.TAB_GAP, equipment.y(), "the tabs are not one over the other");
        assertTrue(PetScreenLayout.TAB_GAP > 0 && !overlap(bag, equipment), "the tabs run into each other");
        assertTrue(PetScreenLayout.TAB_SETBACK < PetScreenLayout.TAB_REACH, "a tab that is shut does not stand out at all");
    }

    @Test
    void theTabsAreBesideThePetsHandAndUnderTheBanner() {
        Rect bag = PetScreenLayout.tab(PetBackpackMenu.TAB_BAG);
        Rect equipment = PetScreenLayout.tab(PetBackpackMenu.TAB_EQUIPMENT);
        Rect hand = new Rect(PetBackpackMenu.MAINHAND_X - 1, PetBackpackMenu.MAINHAND_Y - 1, UiStyle.SLOT, UiStyle.SLOT);

        assertTrue(bag.y() <= hand.y() && equipment.bottom() >= hand.bottom(), "the tabs are not beside the hand");
        assertEquals(hand.y() - bag.y() - (equipment.bottom() - hand.bottom()), 0, "the tabs are not centred on the hand");
        assertTrue(bag.y() >= PetScreenLayout.BANNER_H, "the tabs run up the banner's edge");
        assertTrue(equipment.bottom() <= PetScreenLayout.PANEL_H, "the tabs run past the panel's bottom");
        assertTrue(!overlap(bag, PetScreenLayout.MODEL) && !overlap(equipment, PetScreenLayout.MODEL),
            "a tab runs into the pet's picture");
    }

    @Test
    void thePanelAndItsTabsFitEveryWindowFromTheSmallestUpAndSitInTheMiddleOfIt() {
        for (int width = PanelFit.SMALLEST_WIDTH; width <= 2 * PanelFit.SMALLEST_WIDTH; width++) {
            int left = PetScreenLayout.left(width);
            int leftMargin = left - PetScreenLayout.TAB_REACH;
            int rightMargin = width - (left + PetScreenLayout.PANEL_W);

            assertTrue(leftMargin >= PanelFit.MARGIN, "the tabs start " + leftMargin + " from the left of a window " + width);
            assertTrue(rightMargin >= PanelFit.MARGIN, "the panel ends " + rightMargin + " from the right of a window " + width);
            assertTrue(Math.abs(leftMargin - rightMargin) <= 1, "the panel and its tabs are not in the middle of " + width);
        }
    }
}
