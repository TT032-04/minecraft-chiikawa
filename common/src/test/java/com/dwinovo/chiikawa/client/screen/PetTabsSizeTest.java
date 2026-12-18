package com.dwinovo.chiikawa.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.menu.PetBackpackMenu;
import com.dwinovo.chiikawa.ui.Rect;
import org.junit.jupiter.api.Test;

/** Each tab is as tall as its own name wants, and still stands where the two tabs always stood: outside the left edge. */
class PetTabsSizeTest {
    @Test
    void aLongerNameMakesATallerTab() {
        for (int letters = 1; letters < 8; letters++) {
            assertTrue(PetScreenLayout.tabHeight(letters + 1) > PetScreenLayout.tabHeight(letters),
                "a tab for " + (letters + 1) + " letters is not taller than one for " + letters);
        }
        assertEquals(PetScreenLayout.TAB_H, PetScreenLayout.tabHeight(3));
    }

    @Test
    void twoNamesOfTheUsualLengthMakeTheTabsThatTheLayoutAlwaysHad() {
        Rect[] tabs = PetScreenLayout.tabs(3, 3);

        assertEquals(PetScreenLayout.tab(PetBackpackMenu.TAB_BAG), tabs[PetBackpackMenu.TAB_BAG]);
        assertEquals(PetScreenLayout.tab(PetBackpackMenu.TAB_EQUIPMENT), tabs[PetBackpackMenu.TAB_EQUIPMENT]);
    }

    @Test
    void eachTabIsAsTallAsItsOwnNameAndTheTwoStayOutsideTheEdgeBetweenTheBannerAndTheBottom() {
        for (int bag = 1; bag <= 6; bag++) {
            for (int equipment = 1; equipment <= 6; equipment++) {
                Rect[] tabs = PetScreenLayout.tabs(bag, equipment);
                Rect first = tabs[PetBackpackMenu.TAB_BAG];
                Rect second = tabs[PetBackpackMenu.TAB_EQUIPMENT];
                String names = bag + " and " + equipment + " letters";

                assertEquals(PetScreenLayout.tabHeight(bag), first.height(), "the bag tab is not its name's height: " + names);
                assertEquals(PetScreenLayout.tabHeight(equipment), second.height(),
                    "the equipment tab is not its name's height: " + names);
                assertEquals(0, first.right(), "the bag tab leaves the panel's edge: " + names);
                assertEquals(0, second.right(), "the equipment tab leaves the panel's edge: " + names);
                assertEquals(-PetScreenLayout.TAB_REACH, first.x(), "the bag tab reaches further than the margin: " + names);
                assertEquals(first.bottom() + PetScreenLayout.TAB_GAP, second.y(), "the tabs are not one over the other: " + names);
                assertTrue(first.y() >= PetScreenLayout.BANNER_H, "the tabs run up the banner's edge: " + names);
                assertTrue(second.bottom() <= PetScreenLayout.PANEL_H, "the tabs run past the panel's bottom: " + names);
            }
        }
    }
}
