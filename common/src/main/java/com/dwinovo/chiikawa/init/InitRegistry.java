package com.dwinovo.chiikawa.init;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.entity.job.JobIds;
import com.dwinovo.chiikawa.entity.job.api.PetCapability;
import com.dwinovo.chiikawa.entity.job.impl.BasicJob;
import com.dwinovo.chiikawa.entity.job.impl.MusicianJob;
import com.dwinovo.chiikawa.entity.job.impl.NoneJob;
import com.dwinovo.chiikawa.platform.Services;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

public final class InitRegistry {
    public static final int NONE_ID = 0;
    public static final int FARMER_ID = 1;
    public static final int FENCER_ID = 2;
    public static final int ARCHER_ID = 3;
    public static final int MUSICIAN_ID = 4;
    public static final int LANCER_ID = 5;
    public static final int LUMBERJACK_ID = 6;
    /** Seven is the miner's, which is not made yet. */
    public static final int FISHER_ID = 8;

    public static final ResourceKey<Registry<PetCapability>> PET_JOB_KEY = ResourceKey.createRegistryKey(
        new ResourceLocation(Constants.MOD_ID, "pet_jobs")
    );

    public static final Registry<PetCapability> PET_JOB_REGISTRY = Services.REGISTRY.createRegistry(
        PET_JOB_KEY,
        JobIds.NONE,
        true
    );

    public static final Supplier<PetCapability> NONE = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.NONE,
        () -> new NoneJob(NONE_ID)
    );
    public static final Supplier<PetCapability> FARMER = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.FARMER,
        () -> new BasicJob(
            FARMER_ID,
            10,
            InitTag.ENTITY_FARMER_TOOLS
        )
    );
    public static final Supplier<PetCapability> FENCER = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.FENCER,
        () -> new BasicJob(
            FENCER_ID,
            10,
            InitTag.ENTITY_FENCER_TOOLS
        )
    );
    public static final Supplier<PetCapability> ARCHER = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.ARCHER,
        () -> new BasicJob(
            ARCHER_ID,
            10,
            InitTag.ENTITY_ARCHER_TOOLS
        )
    );
    public static final Supplier<PetCapability> MUSICIAN = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.MUSICIAN,
        () -> new MusicianJob(
            MUSICIAN_ID,
            10,
            InitTag.ENTITY_MUSICIAN_TOOLS
        )
    );
    public static final Supplier<PetCapability> LANCER = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.LANCER,
        () -> new BasicJob(
            LANCER_ID,
            10,
            InitTag.ENTITY_LANCER_TOOLS
        )
    );
    public static final Supplier<PetCapability> LUMBERJACK = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.LUMBERJACK,
        () -> new BasicJob(
            LUMBERJACK_ID,
            10,
            InitTag.ENTITY_LUMBERJACK_TOOLS
        )
    );
    public static final Supplier<PetCapability> FISHER = Services.REGISTRY.register(
        PET_JOB_KEY,
        JobIds.FISHER,
        () -> new BasicJob(
            FISHER_ID,
            10,
            InitTag.ENTITY_FISHER_TOOLS
        )
    );

    private InitRegistry() {
    }

    public static void init() {
        // Force class loading before platform event bus registration.
    }

    public static PetCapability getCapabilityFromId(int id) {
        if (id == FARMER_ID) {
            return FARMER.get();
        }
        if (id == FENCER_ID) {
            return FENCER.get();
        }
        if (id == ARCHER_ID) {
            return ARCHER.get();
        }
        if (id == MUSICIAN_ID) {
            return MUSICIAN.get();
        }
        if (id == LANCER_ID) {
            return LANCER.get();
        }
        if (id == LUMBERJACK_ID) {
            return LUMBERJACK.get();
        }
        if (id == FISHER_ID) {
            return FISHER.get();
        }
        return NONE.get();
    }
}
