package com.dwinovo.chiikawa.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HungerLevelTest {
    @Test
    void theBandsAreTheOnesTheBarIsToldBy() {
        assertEquals(HungerLevel.FULL, HungerLevel.of(20));
        assertEquals(HungerLevel.FULL, HungerLevel.of(16));
        assertEquals(HungerLevel.NORMAL, HungerLevel.of(15));
        assertEquals(HungerLevel.NORMAL, HungerLevel.of(11));
        assertEquals(HungerLevel.CAUTION, HungerLevel.of(10));
        assertEquals(HungerLevel.CAUTION, HungerLevel.of(7));
        assertEquals(HungerLevel.HUNGRY, HungerLevel.of(6));
        assertEquals(HungerLevel.HUNGRY, HungerLevel.of(1));
        assertEquals(HungerLevel.STARVING, HungerLevel.of(0));
    }

    @Test
    void theHungryBandsEndAtTheLineThePetEatsAt() {
        for (int food = 0; food <= AbstractPet.MAX_FOOD; food++) {
            boolean hungry = HungerLevel.of(food) == HungerLevel.HUNGRY || HungerLevel.of(food) == HungerLevel.STARVING;
            assertEquals(food <= AbstractPet.HUNGRY_AT, hungry, "at " + food);
        }
    }

    @Test
    void theMealTargetIsAboveTheHungryLineAndWithinTheBar() {
        assertTrue(AbstractPet.MEAL_TARGET > AbstractPet.HUNGRY_AT);
        assertTrue(AbstractPet.MEAL_TARGET <= AbstractPet.MAX_FOOD);
    }
}
