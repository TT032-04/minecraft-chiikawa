package com.dwinovo.chiikawa.entity.brain.errand.work.action;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.entity.brain.errand.Check;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandSettings;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandTunings;
import com.dwinovo.chiikawa.entity.brain.errand.Offers;
import com.dwinovo.chiikawa.entity.brain.errand.rest.RestStore;
import com.dwinovo.chiikawa.entity.brain.errand.run.Routine;
import com.dwinovo.chiikawa.entity.brain.errand.step.Fishing;
import com.dwinovo.chiikawa.entity.brain.errand.view.PetView;
import com.dwinovo.chiikawa.entity.brain.errand.work.Work;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkAction;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkTarget;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Walks to the shore the work sensor chose and fishes there for a while, see {@link Fishing}. The work's target is a
 * shore, a block the pet can stand in with still water at its foot, and its counter what each catch counts towards a
 * slip. The walk is the one to a block, which is done once the pet is on it, and a pet that could not get there leaves
 * that spot alone for a while and not other spots along the water.
 *
 * <p>Takes the tuning of {@link HarvestBlockAction}: the speed, how near it has to be, and the wear of the rod, which
 * here is for each catch.
 */
public final class FishAction implements WorkAction<Site, ErrandTunings.HarvestBlock> {
    public static final ResourceLocation ID = new ResourceLocation(Constants.MOD_ID, "fish");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Codec<ErrandTunings.HarvestBlock> tuningCodec() {
        return ErrandTunings.HarvestBlock.CODEC;
    }

    @Override
    public Optional<String> refuses(Optional<WorkTarget> target) {
        return WorkTarget.neededBy("fish", target, WorkTarget.Kind.SHORE);
    }

    @Override
    public Offers<Site> offers(Work<Site, ErrandTunings.HarvestBlock> work, ResourceLocation errand, PetView view,
            ErrandTunings.HarvestBlock tuning) {
        return Site.offers(work, errand, view);
    }

    @Override
    public Check stillWanted(Work<Site, ErrandTunings.HarvestBlock> work, ResourceLocation errand, Site plan,
            PetView view, ErrandTunings.HarvestBlock tuning) {
        return plan.stillChosen(work, errand, view);
    }

    @Override
    public Routine routine(Work<Site, ErrandTunings.HarvestBlock> work, Site plan,
            ErrandSettings<ErrandTunings.HarvestBlock> settings) {
        ErrandTunings.HarvestBlock tuning = settings.tuning();
        BlockPos spot = plan.where().pos();
        return Routine.of(
            Site.walk(spot, tuning.speed(), tuning.reachSqr(), settings.maxTicks(), tuning.noWayTicks()),
            Routine.step(() -> new Fishing(spot, work.counter(), tuning.toolWear())));
    }

    @Override
    public RestStore.Kind restStore() {
        return RestStore.subjects();
    }
}
