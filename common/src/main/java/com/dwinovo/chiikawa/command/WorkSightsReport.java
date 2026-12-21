package com.dwinovo.chiikawa.command;

import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.brain.constraint.PetAnchor;
import com.dwinovo.chiikawa.entity.brain.constraint.PetConstraints;
import com.dwinovo.chiikawa.entity.brain.constraint.PetOwnership;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkTarget;
import com.dwinovo.chiikawa.entity.brain.sensor.WorkSights;
import com.dwinovo.chiikawa.entity.job.JobWork;
import com.dwinovo.chiikawa.entity.job.Sight;
import com.dwinovo.chiikawa.utils.Trees;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a pet's work sensor has to go on, for {@code /chiikawa debug sights}: where the pet's area is and how far it
 * reaches, how far the job looks, what the sensor remembers for each work done to blocks and why each is or is not one the
 * pet may work, and the logs nearby that might be trees, each with the reason it is one or is not. It is for telling
 * apart a pet that sees no tree because there is none to see from one that sees one and may not, or will not, work it.
 * It reads the world and the pet and changes neither.
 */
final class WorkSightsReport {
    /** How far from the pet logs are looked for: well beyond what the pet looks, so that a tree just out of its sight is found. */
    private static final int LOOK_RADIUS = 24;
    private static final int LOOK_VERTICAL = 8;
    /** How many logs are told of, nearest first. */
    private static final int MOST_LOGS = 6;

    private WorkSightsReport() {
    }

    /** @return the lines of the report, one to a line of the chat */
    static List<String> of(AbstractPet pet) {
        List<String> lines = new ArrayList<>();
        if (!(pet.level() instanceof ServerLevel level)) {
            return lines;
        }
        PetAnchor anchor = PetConstraints.anchorOf(pet, PetOwnership.of(pet));
        GlobalPos at = GlobalPos.of(level.dimension(), pet.blockPosition());
        lines.add("directive " + pet.getPetDirective() + ", job " + pet.getCapabilityId() + ", pet at " + pet.blockPosition().toShortString());
        lines.add("area center " + anchor.center().pos().toShortString() + " (" + distance(anchor.center().pos(), pet.blockPosition())
            + " from the pet), reach " + anchor.reach() + ", leash " + anchor.leash());
        Optional<Sight> sight = JobWork.sightOf(pet);
        lines.add(sight.map(found -> "sight: radius " + found.radius() + ", vertical " + found.verticalRange() + ", forgets beyond "
            + found.forgetDistance() + ", backoff " + found.backoffStepTicks() + "t x" + found.emptyStreakLimit())
            .orElse("sight: none, the job has no work done to blocks, so nothing is looked for"));
        long now = level.getGameTime();
        for (WorkSights.BlockWork work : WorkSights.blockWorksOf(pet)) {
            List<BlockPos> remembered = WorkSights.remembered(pet, work.errand());
            lines.add(work.errand() + ": remembers " + remembered.size());
            for (BlockPos pos : remembered.stream().limit(3).toList()) {
                boolean holds = work.kind().holds(level, pet, pos);
                boolean resting = WorkSights.resting(pet, work.errand(), pos, now);
                GlobalPos where = GlobalPos.of(level.dimension(), pos);
                boolean inReach = work.kind() instanceof WorkTarget.Tree ? anchor.admitsFelling(where) : anchor.admits(where, true);
                lines.add("  " + pos.toShortString() + " " + distance(pos, pet.blockPosition()) + " from the pet, "
                    + (holds ? "still holds" : "no longer holds") + ", " + (resting ? "resting" : "not resting") + ", "
                    + (inReach ? "within reach" : "OUT OF REACH"));
            }
        }
        work(level, pet, anchor, lines);
        return lines;
    }

    private static void work(ServerLevel level, AbstractPet pet, PetAnchor anchor, List<String> lines) {
        Optional<WorkTarget.Tree> tree = WorkSights.blockWorksOf(pet).stream()
            .map(WorkSights.BlockWork::kind).filter(WorkTarget.Tree.class::isInstance).map(WorkTarget.Tree.class::cast).findFirst();
        if (tree.isEmpty()) {
            return;
        }
        BlockPos center = pet.blockPosition();
        List<BlockPos> logs = new ArrayList<>();
        for (int dx = -LOOK_RADIUS; dx <= LOOK_RADIUS; dx++) {
            for (int dz = -LOOK_RADIUS; dz <= LOOK_RADIUS; dz++) {
                for (int dy = -LOOK_VERTICAL; dy <= LOOK_VERTICAL; dy++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(tree.get().logs()) && !level.getBlockState(pos.below()).is(tree.get().logs())) {
                        logs.add(pos);
                    }
                }
            }
        }
        logs.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        lines.add("log feet within " + LOOK_RADIUS + ": " + logs.size() + (logs.size() > MOST_LOGS ? " (nearest " + MOST_LOGS + ")" : ""));
        for (BlockPos pos : logs.stream().limit(MOST_LOGS).toList()) {
            lines.add("  " + pos.toShortString() + " " + distance(pos, center) + " from the pet, " + distance(pos, anchor.center().pos())
                + " from the area center, " + verdict(level, pos, tree.get(), anchor));
        }
    }

    private static String verdict(ServerLevel level, BlockPos pos, WorkTarget.Tree tree, PetAnchor anchor) {
        BlockPos below = pos.below();
        String reach = anchor.admitsFelling(GlobalPos.of(level.dimension(), pos)) ? "within reach" : "OUT OF REACH";
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return "not a tree foot: the ground is not solid, " + reach;
        }
        boolean natural = Trees.isNaturalFoot(level, pos, tree.logs());
        int joined = Trees.connectedLogs(level, pos, tree.logs()).size();
        return (natural ? "a tree that grew by itself" : "NOT a tree: no leaves nobody placed on its logs") + ", " + joined
            + " logs joined, " + reach;
    }

    private static String distance(BlockPos from, BlockPos to) {
        return String.format(Locale.ROOT, "%.1f", Math.sqrt(from.distSqr(to)));
    }
}
