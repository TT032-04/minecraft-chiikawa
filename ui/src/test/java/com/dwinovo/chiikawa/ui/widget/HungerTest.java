package com.dwinovo.chiikawa.ui.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.ui.RecordingSurface;
import com.dwinovo.chiikawa.ui.UiTheme;
import org.junit.jupiter.api.Test;

class HungerTest {
    private final RecordingSurface surface = new RecordingSurface();

    @Test
    void aRowIsOneDrumstickForEveryTwoPoints() {
        assertEquals(10, Hunger.count(20));
        assertEquals(5, Hunger.count(9));
    }

    @Test
    void aPetWithNothingLeftStillHasItsRow() {
        Hunger.draw(surface, 0, 0, 0, 20);

        assertFalse(surface.hasRectOf(Hunger.MEAT));
        assertTrue(surface.hasRectOf(UiTheme.SURFACE), () -> "the spent drumsticks left the row: " + surface.rects);
        assertTrue(surface.hasRectOf(UiTheme.INK), "a spent drumstick lost its outline");
    }

    @Test
    void aFullRowIsAllMeat() {
        Hunger.draw(surface, 0, 0, 20, 20);

        assertFalse(surface.hasRectOf(UiTheme.SURFACE), () -> "a full row had a hole in it: " + surface.rects);
    }

    @Test
    void halfADrumstickIsHalfLitAndHalfShaded() {
        Hunger.draw(surface, 0, 0, 1, 2);

        assertEquals(Hunger.MEAT, surface.colorAt(2, 2), "the left half is not lit");
        assertEquals(UiTheme.SURFACE, surface.colorAt(5, 2), "the right half of half a drumstick was lit");
    }

    @Test
    void theRowKeepsToTheWidthItSaysItIs() {
        Hunger.draw(surface, 0, 0, 7, 20);

        for (RecordingSurface.Rectangle rect : surface.rects) {
            assertTrue(rect.x() + rect.width() <= Hunger.width(20),
                () -> "a drumstick spilled out of the row: " + rect);
        }
    }
}
