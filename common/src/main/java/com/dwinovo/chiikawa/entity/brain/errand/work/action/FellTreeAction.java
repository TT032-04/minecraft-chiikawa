package com.dwinovo.chiikawa.entity.brain.errand.work.action;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.entity.brain.errand.Check;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandSettings;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandTunings;
import com.dwinovo.chiikawa.entity.brain.errand.Offers;
import com.dwinovo.chiikawa.entity.brain.errand.rest.RestStore;
import com.dwinovo.chiikawa.entity.brain.errand.run.Routine;
import com.dwinovo.chiikawa.entity.brain.errand.step.Fell;
import com.dwinovo.chiikawa.entity.brain.errand.step.Goal;
import com.dwinovo.chiikawa.entity.brain.errand.step.WalkTo;
import com.dwinovo.chiikawa.entity.brain.errand.view.PetView;
import com.dwinovo.chiikawa.entity.brain.errand.work.Work;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkAction;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkTarget;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Walks to the foot of the tree the work sensor chose and fells it into the bag: the logs of a whole tree at once.
 * The work's target is a tree, its counter what each log counts towards a slip. The foot is a solid block the pet
 * cannot stand in, so the walk is the kind that goes as near as the mover takes it, as a walk to a board is. A pet
 * that could not get to the tree leaves that tree alone for a while and not other trees.
 *
 * <p>Takes the tuning of {@link HarvestBlockAction}: the speed, how near it has to be, and the wear of the tool,
 * which here is for the tree and not for each log.
 */
public final class FellTreeAction implements WorkAction<Site, ErrandTunings.HarvestBlock> {
    public static final ResourceLocation ID = new ResourceLocation(Constants.MOD_ID, "fell_tree");
    /** How near, in blocks, the mover takes the pet to the foot of the tree: next to the trunk. */
    private static final int NEXT_TO_IT = 1;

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
        return WorkTarget.neededBy("fell_tree", target, WorkTarget.Kind.TREE);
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
        BlockPos foot = plan.where().pos();
        WorkTarget.Tree tree = work.targetOf(WorkTarget.Tree.class);
        return Routine.of(
            Routine.step(() -> WalkTo.near(new Goal.Place(foot), tuning.speed(), NEXT_TO_IT, Math.sqrt(tuning.reachSqr()),
                settings.maxTicks())),
            Routine.step(() -> new Fell(foot, tree, work.counter(), tuning.toolWear())));
    }

    @Override
    public RestStore.Kind restStore() {
        return RestStore.subjects();
    }
}
