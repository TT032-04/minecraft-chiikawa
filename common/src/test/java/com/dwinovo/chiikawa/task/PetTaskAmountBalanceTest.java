package com.dwinovo.chiikawa.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.data.PetTaskTypeData;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import org.junit.jupiter.api.Test;

/**
 * The weeding slips ask for little enough to be finished: weeds are slow to come back, so a slip, an expert one
 * included, must not ask for more than a pet can find.
 */
class PetTaskAmountBalanceTest {
    /** The most weeds the largest slip, an expert advanced one, may ask for. */
    private static final int MOST_WEEDS_ASKED = 40;

    @Test
    void weedingSlipsAskForTheLoweredAmounts() {
        IntProvider weeding = amountOf(PetTaskTypeData.WEEDING);
        IntProvider advanced = amountOf(PetTaskTypeData.ADVANCED_WEEDING);
        assertEquals(5, weeding.getMinValue());
        assertEquals(10, weeding.getMaxValue());
        assertEquals(10, advanced.getMinValue());
        assertEquals(20, advanced.getMaxValue());
    }

    @Test
    void theBiggerWeedingSlipStillAsksForMoreThanThePlainOne() {
        IntProvider weeding = amountOf(PetTaskTypeData.WEEDING);
        IntProvider advanced = amountOf(PetTaskTypeData.ADVANCED_WEEDING);
        assertTrue(advanced.getMinValue() >= weeding.getMaxValue(),
            "advanced weeding " + advanced.getMinValue() + "-" + advanced.getMaxValue() + " against plain weeding "
                + weeding.getMinValue() + "-" + weeding.getMaxValue());
    }

    @Test
    void everyDifficultyOfEveryWeedingSlipKeepsClearOfTheNextAndWithinReach() {
        for (var type : new net.minecraft.resources.ResourceLocation[] {
            PetTaskTypeData.WEEDING, PetTaskTypeData.ADVANCED_WEEDING
        }) {
            IntProvider range = amountOf(type);
            RandomSource random = RandomSource.create(11L);
            int[] least = new int[TaskDifficulty.values().length];
            int[] most = new int[TaskDifficulty.values().length];
            for (TaskDifficulty difficulty : TaskDifficulty.values()) {
                int i = difficulty.ordinal();
                least[i] = Integer.MAX_VALUE;
                for (int roll = 0; roll < 500; roll++) {
                    int amount = difficulty.rollAmount(range, random);
                    least[i] = Math.min(least[i], amount);
                    most[i] = Math.max(most[i], amount);
                }
                assertTrue(least[i] >= 1, type + " " + difficulty + " asks for nothing");
                assertTrue(most[i] <= MOST_WEEDS_ASKED, type + " " + difficulty + " asks for as much as " + most[i]);
            }
            for (int i = 1; i < least.length; i++) {
                int harder = i;
                assertTrue(least[i] > most[i - 1], () -> type + ": " + TaskDifficulty.byOrdinal(harder) + " asks for as little as "
                    + least[harder] + ", where " + TaskDifficulty.byOrdinal(harder - 1) + " asks for as much as "
                    + most[harder - 1]);
            }
        }
    }

    private static IntProvider amountOf(net.minecraft.resources.ResourceLocation type) {
        PetTaskType slipType = PetTaskTypeData.all().get(type);
        assertNotNull(slipType, type + " is not a slip type");
        return slipType.amount();
    }
}
