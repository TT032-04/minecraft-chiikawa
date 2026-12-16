package com.dwinovo.chiikawa.data;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.entity.job.JobIds;
import com.dwinovo.chiikawa.qualification.LicenceRequirement;
import com.dwinovo.chiikawa.task.BoardLevels;
import com.dwinovo.chiikawa.task.PetTaskType;
import com.dwinovo.chiikawa.task.PetWorkCounters;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.valueproviders.UniformInt;

/**
 * The generated slip types (gameplay doc, section 3). Hunting slips wait for a board
 * upgrade; everything else goes up from the day the board is placed.
 */
public final class PetTaskTypeData {
    public static final ResourceLocation WEEDING = id("weeding");
    public static final ResourceLocation STREET_PERFORMANCE = id("street_performance");
    public static final ResourceLocation MELEE_HUNTING = id("melee_hunting");
    public static final ResourceLocation RANGED_HUNTING = id("ranged_hunting");
    public static final ResourceLocation LANCE_HUNTING = id("lance_hunting");
    public static final ResourceLocation ADVANCED_WEEDING = id("advanced_weeding");
    public static final ResourceLocation HARVESTING = id("harvesting");
    public static final ResourceLocation LOGGING = id("logging");
    /**
     * The level a board reaches before it puts up the licence-only advanced weeding slips. Every other slip, the
     * hunting of each fighting job included, goes up from the first level, so a new board has work for every job.
     */
    private static final int ADVANCED_WEEDING_LEVEL = 2;
    /** The weeding licence grade, or better, a pet needs to take the bigger weeding slips. */
    private static final int ADVANCED_WEEDING_RANK = 3;

    private PetTaskTypeData() {
    }

    /** @return slip types by id */
    public static Map<ResourceLocation, PetTaskType> all() {
        return Map.of(
            // Farmers are the most common job, so their slips come up the most. Picking
            // mushrooms is not among them: mushrooms are only there to pick at night, so a
            // slip for them left a farmer standing about all day waiting for the dark.
            // Weeds do not grow back quickly, so the amount is kept low enough that a slip, harder ones
            // included, can be finished from the weeds there are (see PetTaskAmountBalanceTest).
            WEEDING, new PetTaskType(JobIds.FARMER, WorkData.WEED_PULLED, vanilla("grass"),
                UniformInt.of(5, 10), reward(WEEDING), 2, BoardLevels.FIRST_LEVEL, Optional.empty()),
            // Reaping ripe crops, counted by the harvest work. It is the farmer's main slip, so it comes up
            // more often than weeding does and a farmer's board is no longer mostly weeds.
            HARVESTING, new PetTaskType(JobIds.FARMER, WorkData.CROP_HARVESTED, vanilla("wheat"),
                UniformInt.of(6, 12), reward(HARVESTING), 3, BoardLevels.FIRST_LEVEL, Optional.empty()),
            // Whole trees for the lumberjack's slip, counted in logs.
            LOGGING, new PetTaskType(JobIds.LUMBERJACK, WorkData.LOG_FELLED, vanilla("oak_log"),
                UniformInt.of(8, 16), reward(LOGGING), 3, BoardLevels.FIRST_LEVEL, Optional.empty()),
            // Seconds of music.
            STREET_PERFORMANCE, new PetTaskType(JobIds.MUSICIAN, WorkData.PLAY_MUSIC_SECOND, vanilla("note_block"),
                UniformInt.of(120, 240), reward(STREET_PERFORMANCE), 1, BoardLevels.FIRST_LEVEL, Optional.empty()),
            // Hunting pays the most and asks the most: a pet that falls loses the slip.
            // It goes up from the first level, so a board has work for every job the day it is placed.
            MELEE_HUNTING, new PetTaskType(JobIds.FENCER, PetWorkCounters.SLAY, vanilla("iron_sword"),
                UniformInt.of(3, 6), reward(MELEE_HUNTING), 2, BoardLevels.FIRST_LEVEL, Optional.empty()),
            RANGED_HUNTING, new PetTaskType(JobIds.ARCHER, PetWorkCounters.SLAY, vanilla("bow"),
                UniformInt.of(3, 6), reward(RANGED_HUNTING), 2, BoardLevels.FIRST_LEVEL, Optional.empty()),
            LANCE_HUNTING, new PetTaskType(JobIds.LANCER, PetWorkCounters.SLAY, vanilla("trident"),
                UniformInt.of(3, 6), reward(LANCE_HUNTING), 2, BoardLevels.FIRST_LEVEL, Optional.empty()),
            // Twice the weeds for two and a half times the pay, for a farmer with grade 3 of
            // the weeding licence or better: what the licence is for, beyond a little more
            // for every slip. Goes up on a board paid up to level 2, the one slip with a level of its own.
            ADVANCED_WEEDING, new PetTaskType(JobIds.FARMER, WorkData.WEED_PULLED, vanilla("tall_grass"),
                UniformInt.of(10, 20), reward(ADVANCED_WEEDING), 1, ADVANCED_WEEDING_LEVEL,
                Optional.of(new LicenceRequirement(QualificationData.WEEDING, ADVANCED_WEEDING_RANK)))
        );
    }

    /** @return the reward loot table of a slip type, {@code <namespace>:pet_task/<path>} */
    public static ResourceLocation reward(ResourceLocation type) {
        return type.withPrefix("pet_task/");
    }

    /** What a slip is pictured as: the work it is about, not what it pays. */
    private static ResourceLocation vanilla(String path) {
        return new ResourceLocation(path);
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(Constants.MOD_ID, path);
    }
}
