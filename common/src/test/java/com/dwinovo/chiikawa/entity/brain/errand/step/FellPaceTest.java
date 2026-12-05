package com.dwinovo.chiikawa.entity.brain.errand.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.utils.Trees;
import org.junit.jupiter.api.Test;

/** How long a tree takes to fell: as much longer as it has more logs, and as much shorter as the axe is better. */
class FellPaceTest {
    private static final float RIGHT = 30.0F;
    private static final float WRONG = 100.0F;
    /** A log's hardness, and the speed of a wooden axe and of an iron one on it. */
    private static final float LOG = 2.0F;
    private static final float WOODEN = 2.0F;
    private static final float IRON = 6.0F;

    private static float ticks(float speed, float divisor, int logs) {
        return 1.0F / Fell.progressPerTick(speed, LOG, divisor, logs);
    }

    @Test
    void oneLogTakesASecondAndAHalfWithAWoodenAxeAsAPlayersMiningDoes() {
        assertEquals(30.0F, ticks(WOODEN, RIGHT, 1), 0.01F);
    }

    @Test
    void aTreeTakesInProportionToItsLogsSoTwentyTakeTwentyTimesOne() {
        assertEquals(20.0F, ticks(WOODEN, RIGHT, 20) / ticks(WOODEN, RIGHT, 1), 0.01F);
        assertEquals(2.0F, ticks(IRON, RIGHT, 10) / ticks(IRON, RIGHT, 5), 0.01F);
    }

    @Test
    void aBetterAxeFellsTheSameTreeInProportionFaster() {
        assertEquals(3.0F, ticks(WOODEN, RIGHT, 12) / ticks(IRON, RIGHT, 12), 0.01F);
        assertTrue(ticks(WOODEN, WRONG, 12) > ticks(WOODEN, RIGHT, 12), "a tool that is not right is not slower");
    }

    @Test
    void theBiggestTreeWithAWoodenAxeIsFelledWithinTheLongestChopping() {
        assertTrue(ticks(WOODEN, RIGHT, Trees.MAX_LOGS) <= Fell.LONGEST_CHOPPING + 0.5F,
            "a wooden axe does not fell the biggest tree in the longest chopping");
    }

    @Test
    void aPetWithNoAxeFellingTheBiggestTreeIsHeldToTheLongestChopping() {
        assertEquals((float) Fell.LONGEST_CHOPPING, ticks(1.0F, RIGHT, Trees.MAX_LOGS), 0.5F);
    }
}
