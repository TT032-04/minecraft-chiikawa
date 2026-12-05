package com.dwinovo.chiikawa.utils;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * What a fisher knows about a shore: which block is one a pet can stand on to fish, and which way the water is from it.
 * Only block reads, no pathfinding, since the work sensor asks it of every block in sight.
 *
 * <p>A fishing spot is the block a pet stands in, and it is one only when all of this holds:
 * <ul>
 *   <li><b>It can be stood in.</b> The pet's block and the one over it are open air, with no liquid and nothing that hurts,
 *       and the block under it is solid on top.</li>
 *   <li><b>The water is at its feet.</b> To one side the water begins at the foot of the bank, as still water, and goes on
 *       for {@link #WATER_AHEAD} blocks with the air above it open, so that a line has somewhere to fall. It is at least
 *       {@link #DEPTH} blocks deep where the line falls and as wide as three blocks there. A puddle, a one block ditch, a
 *       waterfall or a current does not count.</li>
 *   <li><b>It is safe.</b> No lava and no fire within {@link #HAZARD_RANGE} blocks, and no drop of more than
 *       {@link #SAFE_DROP} blocks on any side of the pet, which is the fall a pet that is knocked off its feet walks away
 *       from.</li>
 * </ul>
 */
public final class Shores {
    /** How many blocks of still water a spot has in a line from the bank, the air over them open. */
    public static final int WATER_AHEAD = 2;
    /** How deep the water is where the line falls, which is the second block out from the bank. */
    public static final int DEPTH = 2;
    /** How far, along each horizontal axis, lava or fire may not be. */
    public static final int HAZARD_RANGE = 2;
    /** The most blocks a pet may fall, which hurts it no more than a step. */
    public static final int SAFE_DROP = 3;

    private Shores() {
    }

    /**
     * @param level the world
     * @param feet the block a pet would stand in
     * @return whether a pet can stand there to fish
     */
    public static boolean isFishingSpot(BlockGetter level, BlockPos feet) {
        return waterSide(level, feet).isPresent();
    }

    /**
     * @param level the world
     * @param feet the block a pet would stand in
     * @return the side of the block the water is on, if it is a fishing spot; a spot with water on more than one side gives
     *         the first of them, in the order of {@link Direction.Plane#HORIZONTAL}
     */
    public static Optional<Direction> waterSide(BlockGetter level, BlockPos feet) {
        if (!canStandIn(level, feet)) {
            return Optional.empty();
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (waterAhead(level, feet, side)) {
                // The dearer checks last: only a block next to water that is deep enough gets this far.
                return noHazardNear(level, feet) && noCliffAround(level, feet) ? Optional.of(side) : Optional.empty();
            }
        }
        return Optional.empty();
    }

    /**
     * @param feet the fishing spot
     * @param side the side the water is on, see {@link #waterSide}
     * @return where the line falls: the middle of the water's surface the second block out from the bank, which is what the
     *         pet looks at and where the splashes are
     */
    public static Vec3 castPoint(BlockPos feet, Direction side) {
        BlockPos water = feet.below().relative(side, WATER_AHEAD);
        return new Vec3(water.getX() + 0.5, water.getY() + 0.9, water.getZ() + 0.5);
    }

    /** @return whether a pet fits and stands safe in the block: air above its feet and head and a floor under them */
    private static boolean canStandIn(BlockGetter level, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || !floor.getFluidState().isEmpty() || hurts(floor)) {
            return false;
        }
        return open(level, feet) && open(level, feet.above());
    }

    /** @return whether the block is air a pet can be in: nothing to bump into, no liquid, nothing that hurts */
    private static boolean open(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !hurts(state);
    }

    /** @return whether still water goes out from the foot of the bank this way, deep enough and wide enough to fish */
    private static boolean waterAhead(BlockGetter level, BlockPos feet, Direction side) {
        BlockPos floor = feet.below();
        for (int out = 1; out <= WATER_AHEAD; out++) {
            if (!stillWater(level, floor.relative(side, out)) || !open(level, feet.relative(side, out))) {
                return false;
            }
        }
        BlockPos where = floor.relative(side, WATER_AHEAD);
        for (int down = 1; down < DEPTH; down++) {
            if (!stillWater(level, where.below(down))) {
                return false;
            }
        }
        return stillWater(level, where.relative(side.getClockWise())) && stillWater(level, where.relative(side.getCounterClockWise()));
    }

    /** @return whether the block is water that stays where it is, as a pond does and a river's current and a fall do not */
    private static boolean stillWater(BlockGetter level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }

    private static boolean noHazardNear(BlockGetter level, BlockPos feet) {
        for (int dx = -HAZARD_RANGE; dx <= HAZARD_RANGE; dx++) {
            for (int dz = -HAZARD_RANGE; dz <= HAZARD_RANGE; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos at = feet.offset(dx, dy, dz);
                    if (level.getFluidState(at).is(FluidTags.LAVA) || level.getBlockState(at).is(BlockTags.FIRE)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** @return whether every side of the block has ground or water within a short fall, so that a stumble is not a drop */
    private static boolean noCliffAround(BlockGetter level, BlockPos feet) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean caught = false;
            for (int down = 1; down <= SAFE_DROP && !caught; down++) {
                BlockPos at = feet.relative(side).below(down);
                BlockState state = level.getBlockState(at);
                caught = !state.getCollisionShape(level, at).isEmpty() || !state.getFluidState().isEmpty();
            }
            if (!caught) {
                return false;
            }
        }
        return true;
    }

    /** @return whether standing on or in the block hurts */
    private static boolean hurts(BlockState state) {
        return state.is(Blocks.MAGMA_BLOCK) || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)
            || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.POWDER_SNOW)
            || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.COBWEB) || state.getFluidState().is(FluidTags.LAVA);
    }
}
