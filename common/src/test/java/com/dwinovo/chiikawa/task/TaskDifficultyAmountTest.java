package com.dwinovo.chiikawa.task;

import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import org.junit.jupiter.api.Test;

/** What a slip asks for follows its difficulty: each difficulty has amounts of its own, and a harder one asks for more. */
class TaskDifficultyAmountTest {
    private static final IntProvider[] RANGES = {
        UniformInt.of(8, 16), UniformInt.of(6, 12), UniformInt.of(3, 6), UniformInt.of(16, 32), UniformInt.of(120, 240)
    };

    @Test
    void aHarderDifficultyAlwaysAsksForMoreThanAnEasierOne() {
        for (IntProvider range : RANGES) {
            RandomSource random = RandomSource.create(7L);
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
            }
            for (int i = 1; i < least.length; i++) {
                int harder = i;
                assertTrue(least[i] > most[i - 1], () -> TaskDifficulty.byOrdinal(harder) + " asks for as little as "
                    + least[harder] + " in " + range.getMinValue() + "-" + range.getMaxValue() + ", where "
                    + TaskDifficulty.byOrdinal(harder - 1) + " asks for as much as " + most[harder - 1]);
            }
        }
    }

    @Test
    void aSlipIsNeverForNothing() {
        RandomSource random = RandomSource.create(3L);
        for (TaskDifficulty difficulty : TaskDifficulty.values()) {
            for (int roll = 0; roll < 100; roll++) {
                assertTrue(difficulty.rollAmount(UniformInt.of(1, 1), random) >= 1);
            }
        }
    }
}
