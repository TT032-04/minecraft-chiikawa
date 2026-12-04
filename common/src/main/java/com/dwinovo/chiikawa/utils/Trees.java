package com.dwinovo.chiikawa.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a lumberjack knows about trees: which log is the foot of a tree that grew by itself, and which logs go down
 * with it. Only block reads, no pathfinding, since the work sensor asks it of every log in sight.
 *
 * <p>A log counts as a tree's only when leaves that nobody placed grow on the logs joined to it. A log cabin, a
 * fence post or a pillar of logs has no such leaves, so a pet with an axe leaves what its owner built alone; leaves
 * a player placed are persistent and do not count either.
 */
public final class Trees {
    /** The most logs one tree is felled with, so a huge tree or a wall of logs touching one is not taken whole. */
    public static final int MAX_LOGS = 64;
    /** How far to the side of its foot a tree's logs are followed. */
    private static final int SIDEWAYS = 6;
    /** How far above its foot a tree's logs are followed. */
    private static final int UPWARDS = 32;

    private Trees() {
    }

    /**
     * @param level the world
     * @param pos the block
     * @param logs the tag of the blocks that are logs
     * @return whether the block is a log standing on the ground, in a tree that grew by itself
     */
    public static boolean isNaturalFoot(BlockGetter level, BlockPos pos, TagKey<Block> logs) {
        if (!level.getBlockState(pos).is(logs)) {
            return false;
        }
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (ground.is(logs) || !ground.isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        return hasNaturalLeaves(level, connectedLogs(level, pos, logs));
    }

    /**
     * @param level the world
     * @param foot the log the tree is felled from
     * @param logs the tag of the blocks that are logs
     * @return the foot and the logs joined to it, sideways, up and diagonally as branches grow, never below the foot
     *         and at most {@link #MAX_LOGS}
     */
    public static List<BlockPos> connectedLogs(BlockGetter level, BlockPos foot, TagKey<Block> logs) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = foot.immutable();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && found.size() < MAX_LOGS) {
            BlockPos at = queue.poll();
            found.add(at);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        BlockPos next = at.offset(dx, dy, dz);
                        if (!within(foot, next) || !seen.add(next)) {
                            continue;
                        }
                        if (level.getBlockState(next).is(logs)) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return found;
    }

    private static boolean within(BlockPos foot, BlockPos pos) {
        int up = pos.getY() - foot.getY();
        return up >= 0 && up <= UPWARDS
            && Math.abs(pos.getX() - foot.getX()) <= SIDEWAYS
            && Math.abs(pos.getZ() - foot.getZ()) <= SIDEWAYS;
    }

    private static boolean hasNaturalLeaves(BlockGetter level, List<BlockPos> logs) {
        for (BlockPos log : logs) {
            for (Direction side : Direction.values()) {
                BlockState next = level.getBlockState(log.relative(side));
                if (next.getBlock() instanceof LeavesBlock && next.hasProperty(LeavesBlock.PERSISTENT)
                    && !next.getValue(LeavesBlock.PERSISTENT)) {
                    return true;
                }
            }
        }
        return false;
    }
}
