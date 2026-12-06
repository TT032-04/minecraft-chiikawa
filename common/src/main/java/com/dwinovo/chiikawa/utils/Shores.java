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
 *       and the block under it is something a pet stands on: any block with a top, a slab or a path as well as a full
 *       block, so the banks of a pool somebody built count as much as the banks of a pond.</li>
 *   <li><b>The water is at its feet.</b> To one side the water begins at the foot of the bank as still water, with nothing
 *       but air, or at most a fence or a slab, over it. A pool is still water on the surface within two blocks of that
 *       edge, at least {@link #MIN_POOL} blocks of it, so a hole dug one deep and as wide as two blocks, filled from a
 *       bucket, is a place to fish, and a puddle of a block or two, a ditch of three, a waterfall or a current is not.
 *       How deep it is does not matter: a line falls in one block of water as in ten.</li>
 *   <li><b>It is safe.</b> No lava and no fire within {@link #HAZARD_RANGE} blocks, and no drop of more than
 *       {@link #SAFE_DROP} blocks on any side of the pet, which is the fall a pet that is knocked off its feet walks away
 *       from.</li>
 * </ul>
 */
public final class Shores {
    /** How many blocks of still water the surface of a pool has near the foot of the bank, at the least. */
    public static final int MIN_POOL = 4;
    /** How far from the water at the foot of the bank, along each horizontal axis, the surface is counted as the pool's. */
    public static final int POOL_RANGE = 2;
    /** How far out from the bank the line may fall, if the water goes so far. */
    public static final int CAST_RANGE = 3;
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
                // The dearer checks last: only a block next to a pool gets this far.
                return noHazardNear(level, feet) && noCliffAround(level, feet) ? Optional.of(side) : Optional.empty();
            }
        }
        return Optional.empty();
    }

    /**
     * @param level the world
     * @param feet the fishing spot
     * @param side the side the water is on, see {@link #waterSide}
     * @return where the line falls: the surface of the furthest still water in a line from the foot of the bank, up to
     *         {@link #CAST_RANGE} blocks out, which is what the pet looks at and where the splashes are
     */
    public static Vec3 castPoint(BlockGetter level, BlockPos feet, Direction side) {
        BlockPos water = feet.below().relative(side);
        for (int out = 2; out <= CAST_RANGE && stillWater(level, feet.below().relative(side, out)); out++) {
            water = feet.below().relative(side, out);
        }
        return new Vec3(water.getX() + 0.5, water.getY() + 0.9, water.getZ() + 0.5);
    }

    /** @return whether a pet fits and stands safe in the block: air above its feet and head and a floor under them */
    private static boolean canStandIn(BlockGetter level, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        // A floor is anything with a top to stand on, which a slab and a path have as a block does; not water, not what hurts.
        if (floor.getCollisionShape(level, below).isEmpty() || !floor.getFluidState().isEmpty() || hurts(floor)) {
            return false;
        }
        return open(level, feet) && open(level, feet.above());
    }

    /** @return whether the block is air a pet can be in: nothing to bump into, no liquid, nothing that hurts */
    private static boolean open(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !hurts(state);
    }

    /** @return whether the water below the block is in the open: no liquid over it and no whole block of a roof */
    private static boolean exposed(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && !state.isCollisionShapeFullBlock(level, pos);
    }

    /** @return whether still water is at the foot of the bank this way, in the open, and part of a pool big enough to fish */
    private static boolean waterAhead(BlockGetter level, BlockPos feet, Direction side) {
        BlockPos edge = feet.below().relative(side);
        if (!stillWater(level, edge) || !exposed(level, feet.relative(side))) {
            return false;
        }
        int pool = 0;
        for (int dx = -POOL_RANGE; dx <= POOL_RANGE; dx++) {
            for (int dz = -POOL_RANGE; dz <= POOL_RANGE; dz++) {
                if (stillWater(level, edge.offset(dx, 0, dz)) && ++pool >= MIN_POOL) {
                    return true;
                }
            }
        }
        return false;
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
