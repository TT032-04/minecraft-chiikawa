package com.dwinovo.chiikawa.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.data.LaborBoardLevelData;
import com.dwinovo.chiikawa.data.PetTaskTypeData;
import com.dwinovo.chiikawa.entity.job.JobIds;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A board has work for every job the day it is placed: no job waits for an upgrade, and the job filter offers all of
 * them. Only a slip with a licence of its own to ask for may wait for a level.
 */
class BoardFirstLevelJobsTest {
    private static final List<ResourceLocation> JOBS = List.of(
        JobIds.FARMER, JobIds.LUMBERJACK, JobIds.MUSICIAN, JobIds.FENCER, JobIds.ARCHER, JobIds.LANCER);

    @Test
    void theFilterOfAFirstLevelBoardOffersEveryJob() {
        List<ResourceLocation> offered = BoardSlips.jobsAt(types(), LaborBoardLevelData.LEVELS, BoardLevels.FIRST_LEVEL);

        assertEquals(JOBS.stream().sorted().toList(), offered);
    }

    @Test
    void onlyASlipWithALicenceToAskForWaitsForALevel() {
        for (Map.Entry<ResourceLocation, PetTaskType> entry : types().entrySet()) {
            PetTaskType type = entry.getValue();
            assertTrue(type.minLevel() == BoardLevels.FIRST_LEVEL || type.requires().isPresent(),
                () -> entry.getKey() + " waits for board level " + type.minLevel() + " with no licence to ask for");
        }
    }

    @Test
    void everyJobHasASlipItsOwnToSetTheFilterTo() {
        SortedMap<ResourceLocation, PetTaskType> types = types();
        for (ResourceLocation job : JOBS) {
            assertTrue(types.values().stream().anyMatch(type -> type.capability().equals(job)
                    && type.minLevel() == BoardLevels.FIRST_LEVEL && type.requires().isEmpty()),
                () -> job + " has no slip a first level board puts up for anyone");
        }
    }

    @Test
    void aFirstLevelBoardSetToAJobPutsUpOnlyThatJobsSlips() {
        for (ResourceLocation job : JOBS) {
            Set<ResourceLocation> seen = new HashSet<>();
            for (long day = 0; day < 20; day++) {
                long seed = BoardSlips.seed(5L, day, BlockPos.ZERO);
                BoardSlips.roll(seed, types(), LaborBoardLevelData.LEVELS, BoardLevels.FIRST_LEVEL, java.util.Optional.of(job))
                    .forEach(slot -> seen.add(slot.slip().capability()));
            }
            assertEquals(Set.of(job), seen, "a board set to " + job + " put up " + seen);
        }
    }

    private static SortedMap<ResourceLocation, PetTaskType> types() {
        return new TreeMap<>(PetTaskTypeData.all());
    }
}
