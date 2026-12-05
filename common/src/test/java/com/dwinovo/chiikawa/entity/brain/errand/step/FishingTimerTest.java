package com.dwinovo.chiikawa.entity.brain.errand.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** How a fisher's clock runs: a timer that Lure shortens, a chance at each, and a session that ends before its errand does. */
class FishingTimerTest {
    @Test
    void aTimerIsFiveSecondsWithoutLureAndAFullSecondShorterForEachLevel() {
        assertEquals(100, Fishing.intervalTicks(0));
        assertEquals(80, Fishing.intervalTicks(1));
        assertEquals(40, Fishing.intervalTicks(3));
    }

    @Test
    void noLureEverMakesATimerShorterThanItsFloorAndALureThatIsNotThereMakesItNoLonger() {
        assertEquals(Fishing.MIN_INTERVAL, Fishing.intervalTicks(10));
        assertEquals(Fishing.BASE_INTERVAL, Fishing.intervalTicks(-1));
    }

    @Test
    void aCatchTakesTheTimerOverTheChanceOfABite() {
        assertEquals(200.0F, Fishing.averageTicksPerCatch(0), 0.01F);
        assertEquals(80.0F, Fishing.averageTicksPerCatch(3), 0.01F);
        assertTrue(Fishing.CATCH_CHANCE > 0.0F && Fishing.CATCH_CHANCE < 1.0F, "a chance that is certain or never is not a chance");
    }

    @Test
    void aSessionOfCatchesFitsTheSessionOfTicksSoItIsOverByCatchesAndNotByTheClock() {
        assertTrue(Fishing.CATCHES_PER_SESSION * Fishing.averageTicksPerCatch(0) < Fishing.LONGEST_SESSION,
            "a rod with no lure does not bring in a session's catches in a session's time");
    }
}
