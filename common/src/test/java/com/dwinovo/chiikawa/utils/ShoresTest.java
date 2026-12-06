package com.dwinovo.chiikawa.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import com.dwinovo.chiikawa.testing.TestTags;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Where a fisher stands: a pool somebody dug counts as much as a pond, a puddle, a ditch and a current do not, and nothing
 * that burns or drops the pet is within reach of the spot. The world is a flat field of grass, four blocks of ground
 * deep, with air above it, and the pet's feet are at {@code (0, 64, 0)}.
 */
class ShoresTest {
    private static final BlockPos FEET = new BlockPos(0, 64, 0);
    private static final int GROUND_TOP = 63;

    /** The game binds these when a world loads, and a case here has none: water, lava and fire are what the tags say. */
    @SuppressWarnings("deprecation")
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        TestTags.bind(Fluids.WATER.builtInRegistryHolder(), FluidTags.WATER);
        TestTags.bind(Fluids.FLOWING_WATER.builtInRegistryHolder(), FluidTags.WATER);
        TestTags.bind(Fluids.LAVA.builtInRegistryHolder(), FluidTags.LAVA);
        TestTags.bind(Fluids.FLOWING_LAVA.builtInRegistryHolder(), FluidTags.LAVA);
        TestTags.bind(Blocks.FIRE.builtInRegistryHolder(), BlockTags.FIRE);
    }

    @SuppressWarnings("deprecation")
    @AfterAll
    static void unbind() {
        TestTags.bind(Fluids.WATER.builtInRegistryHolder(), null);
        TestTags.bind(Fluids.FLOWING_WATER.builtInRegistryHolder(), null);
        TestTags.bind(Fluids.LAVA.builtInRegistryHolder(), null);
        TestTags.bind(Fluids.FLOWING_LAVA.builtInRegistryHolder(), null);
        TestTags.bind(Blocks.FIRE.builtInRegistryHolder(), null);
    }

    /** A world kept in a map, with air wherever nothing is put. */
    private static final class Grid implements BlockGetter {
        private final Map<BlockPos, BlockState> blocks = new HashMap<>();

        void set(int x, int y, int z, BlockState state) {
            blocks.put(new BlockPos(x, y, z), state);
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    private static Grid field() {
        Grid grid = new Grid();
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                grid.set(x, GROUND_TOP, z, Blocks.GRASS_BLOCK.defaultBlockState());
                for (int y = GROUND_TOP - 3; y < GROUND_TOP; y++) {
                    grid.set(x, y, z, Blocks.DIRT.defaultBlockState());
                }
            }
        }
        return grid;
    }

    /** Fills the surface of the ground at these columns with still water: a hole dug one deep and filled from a bucket. */
    private static void pool(Grid grid, int fromX, int toX, int fromZ, int toZ) {
        for (int x = fromX; x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
                grid.set(x, GROUND_TOP, z, Blocks.WATER.defaultBlockState());
            }
        }
    }

    @Test
    void aHoleDugOneDeepAndTwoBlocksWideFilledFromABucketIsAPlaceToFish() {
        Grid grid = field();
        pool(grid, 1, 2, 0, 1);

        assertEquals(Optional.of(Direction.EAST), Shores.waterSide(grid, FEET));
        assertTrue(Shores.isFishingSpot(grid, FEET));
    }

    @Test
    void aPoolOfThreeByThreeIsOneFromEverySideOfIt() {
        Grid grid = field();
        pool(grid, 2, 4, -1, 1);

        assertEquals(Optional.of(Direction.EAST), Shores.waterSide(grid, new BlockPos(1, 64, 0)));
        assertEquals(Optional.of(Direction.WEST), Shores.waterSide(grid, new BlockPos(5, 64, 0)));
        assertEquals(Optional.of(Direction.SOUTH), Shores.waterSide(grid, new BlockPos(3, 64, -2)));
    }

    @Test
    void aPuddleOfABlockOrTwoAndADitchOfThreeAreNotPoolsToFishIn() {
        Grid puddle = field();
        pool(puddle, 1, 1, 0, 0);
        Grid pair = field();
        pool(pair, 1, 2, 0, 0);
        Grid ditch = field();
        pool(ditch, 1, 1, -1, 1);

        assertFalse(Shores.isFishingSpot(puddle, FEET));
        assertFalse(Shores.isFishingSpot(pair, FEET));
        assertFalse(Shores.isFishingSpot(ditch, FEET));
    }

    @Test
    void waterThatFlowsIsNotAPlaceToFishAsStillWaterIs() {
        Grid grid = field();
        pool(grid, 1, 2, 0, 1);
        grid.set(1, GROUND_TOP, 0, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));
        grid.set(1, GROUND_TOP, 1, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));

        assertFalse(Shores.isFishingSpot(grid, FEET));
    }

    @Test
    void aBankOfSlabsOrAPathIsStoodOnAsABankOfBlocksIs() {
        Grid grid = field();
        pool(grid, 1, 2, 0, 1);
        grid.set(0, GROUND_TOP, 0, Blocks.STONE_SLAB.defaultBlockState());

        assertTrue(Shores.isFishingSpot(grid, FEET));
    }

    @Test
    void aRoofOverTheBankOrAFloorOfWaterIsNoPlaceToStand() {
        Grid roofed = field();
        pool(roofed, 1, 2, 0, 1);
        roofed.set(0, 65, 0, Blocks.STONE.defaultBlockState());
        Grid afloat = field();
        pool(afloat, 1, 2, 0, 1);
        afloat.set(0, GROUND_TOP, 0, Blocks.WATER.defaultBlockState());

        assertFalse(Shores.isFishingSpot(roofed, FEET));
        assertFalse(Shores.isFishingSpot(afloat, FEET));
    }

    @Test
    void lavaOrFireNearTheSpotAndADropBesideItMakeItUnsafe() {
        Grid lava = field();
        pool(lava, 1, 2, 0, 1);
        lava.set(-2, 64, 0, Blocks.LAVA.defaultBlockState());
        Grid fire = field();
        pool(fire, 1, 2, 0, 1);
        fire.set(0, 64, -2, Blocks.FIRE.defaultBlockState());
        Grid cliff = field();
        pool(cliff, 1, 2, 0, 1);
        for (int y = GROUND_TOP - 3; y <= GROUND_TOP; y++) {
            cliff.set(-1, y, 0, Blocks.AIR.defaultBlockState());
        }

        assertFalse(Shores.isFishingSpot(lava, FEET));
        assertFalse(Shores.isFishingSpot(fire, FEET));
        assertFalse(Shores.isFishingSpot(cliff, FEET));
    }

    @Test
    void theLineFallsOnTheFurthestStillWaterInAStraightLineAndNoFurtherThanTheCastRange() {
        Grid grid = field();
        pool(grid, 1, 2, 0, 1);
        Grid wide = field();
        pool(wide, 1, 6, -1, 1);

        Vec3 line = Shores.castPoint(grid, FEET, Direction.EAST);
        Vec3 far = Shores.castPoint(wide, FEET, Direction.EAST);

        assertEquals(2.5, line.x, 1.0e-6);
        assertEquals(GROUND_TOP + 0.9, line.y, 1.0e-6);
        assertEquals(0.5, line.z, 1.0e-6);
        assertEquals(Shores.CAST_RANGE + 0.5, far.x, 1.0e-6);
    }
}
