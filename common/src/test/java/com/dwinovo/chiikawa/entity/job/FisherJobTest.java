package com.dwinovo.chiikawa.entity.job;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.data.ErrandSettingsData;
import com.dwinovo.chiikawa.data.JobWorkData;
import com.dwinovo.chiikawa.data.PetTaskTypeData;
import com.dwinovo.chiikawa.data.WorkData;
import com.dwinovo.chiikawa.entity.anim.PetJobRole;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandSettings;
import com.dwinovo.chiikawa.entity.brain.errand.step.Fishing;
import com.dwinovo.chiikawa.entity.brain.errand.work.Work;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkTarget;
import com.dwinovo.chiikawa.task.PetTaskType;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The fisher is a job of its own: a role its animations know, work done to a shore, and a slip that counts its catches. */
class FisherJobTest {
    /** The ids a job has in the pet's saved data, which is why they are written out and not read from the registry. */
    private static final int FISHER = 8;
    private static final int MINER_RESERVED = 7;

    @Test
    void theAnimationLayerKnowsTheFisherByItsIdAndLeavesTheMinersIdFree() {
        assertEquals(PetJobRole.FISHER, PetJobRole.fromId(FISHER));
        assertEquals(PetJobRole.NONE, PetJobRole.fromId(MINER_RESERVED));
        assertEquals(PetJobRole.LUMBERJACK, PetJobRole.fromId(6));
    }

    @Test
    void theFishWorkIsDoneToAShoreAndCountsACatchEachTime() {
        Work<?, ?> fish = WorkData.all().get(WorkData.FISH);

        assertInstanceOf(WorkTarget.Shore.class, fish.target().orElseThrow());
        assertEquals(Optional.of(WorkData.FISH_CAUGHT), fish.counter());
        assertEquals(Optional.empty(), fish.action().refuses(fish.target()));
    }

    @Test
    void theFisherFishesBeforeItPutsTheCatchAwayAndLooksAlongTheWater() {
        JobWork work = JobWorkData.all().get(JobIds.FISHER);

        assertEquals(java.util.List.of(WorkData.FISH, WorkData.DELIVER), work.work());
        assertEquals(Optional.of(new Sight(10, 4, 16.0, 30, 3)), work.sight());
    }

    @Test
    void fishingWaitsForFullBagsBeforeDeliveryAndHasRoomForAWholeSession() {
        ErrandSettings<?> fish = ErrandSettingsData.all().get(WorkData.FISH);
        ErrandSettings<?> deliver = ErrandSettingsData.all().get(WorkData.DELIVER);

        assertTrue(deliver.yieldsTo().contains(WorkData.FISH), "a fisher puts its catch away while it still has a spot");
        assertTrue(fish.maxTicks() > Fishing.LONGEST_SESSION, "the errand has no time to walk to the shore");
        assertTrue(fish.rests().gaveUp().lasts(), "a spot the pet gave up on is not tried again at once");
    }

    @Test
    void theFishingSlipIsTheFishersAndCountsItsCatches() {
        PetTaskType slip = PetTaskTypeData.all().get(PetTaskTypeData.FISHING);

        assertEquals(JobIds.FISHER, slip.capability());
        assertEquals(WorkData.FISH_CAUGHT, slip.counter());
    }
}
