package com.dwinovo.chiikawa.gametest;

import static com.dwinovo.chiikawa.gametest.GameTestKit.MIDNIGHT;
import static com.dwinovo.chiikawa.gametest.GameTestKit.NOON;
import static com.dwinovo.chiikawa.gametest.GameTestKit.carries;
import static com.dwinovo.chiikawa.gametest.GameTestKit.count;
import static com.dwinovo.chiikawa.gametest.GameTestKit.holding;
import static com.dwinovo.chiikawa.gametest.GameTestKit.ownedPet;
import static com.dwinovo.chiikawa.gametest.GameTestKit.settleWorld;
import static com.dwinovo.chiikawa.gametest.GameTestKit.wildPet;
import static com.dwinovo.chiikawa.gametest.GameTestKit.worker;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.data.WorkData;
import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandIds;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandType;
import com.dwinovo.chiikawa.entity.brain.errand.Errands;
import com.dwinovo.chiikawa.entity.job.JobWork;
import com.dwinovo.chiikawa.init.InitRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * The two jobs that {@link JobGameTests} does not say anything of: the lancer, who is a pet with a trident in its hand, and
 * the lumberjack, who is one with an axe. The tool makes the job, the job offers its work in the order its file names it, a
 * lumberjack fells a tree that grew by itself whole into its bag and leaves what a player built, and a lancer that has thrown
 * its trident has it back.
 */
@GameTestHolder(Constants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LancerLumberjackGameTests {
    private static final String BATCH = "chiikawa_lancer_lumberjack";
    /** The floor is at y 1 and its blocks start at x and z 1: the template is laid one in. */
    private static final int STAND = 2;
    /** Long enough to walk across the yard and chop at a small tree with an iron axe. */
    private static final int FELLING_TICKS = 1800;
    /** How long a pet is watched not doing something before we call it proof. */
    private static final int LEAVE_IT_TICKS = 400;
    /** Long enough for the pet to throw, fetch and finish what it started. */
    private static final int FIGHT_TICKS = 1200;
    /** How long after the foe is down the trident is looked for in the hand. */
    private static final int AFTERWARDS = 120;
    private static final int LOGS = 3;
    private static final List<Item> AXES = List.of(Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.GOLDEN_AXE,
        Items.DIAMOND_AXE, Items.NETHERITE_AXE);

    @BeforeBatch(batch = BATCH)
    public static void settle(ServerLevel level) {
        settleWorld(level, Difficulty.NORMAL, NOON);
    }

    /** A trident makes a lancer, any axe a lumberjack, and an emptied hand makes neither. */
    @GameTest(template = "floor8", batch = BATCH, timeoutTicks = 100)
    public static void a_trident_makes_a_lancer_and_an_axe_a_lumberjack(GameTestHelper helper) {
        AbstractPet pet = wildPet(helper, new BlockPos(3, STAND, 3));

        holding(pet, Items.TRIDENT);
        helper.assertTrue(pet.getPetJobId() == InitRegistry.LANCER_ID, "a trident did not make a lancer");
        for (Item axe : AXES) {
            holding(pet, axe);
            helper.assertTrue(pet.getPetJobId() == InitRegistry.LUMBERJACK_ID, axe + " did not make a lumberjack");
        }
        holding(pet, Items.IRON_SWORD);
        helper.assertTrue(pet.getPetJobId() == InitRegistry.FENCER_ID, "a sword did not make a fencer, with an axe before it");
        holding(pet, Items.AIR);
        helper.assertTrue(pet.getPetJobId() == InitRegistry.NONE.get().id(), "an emptied hand left the pet with its old job");
        helper.succeed();
    }

    /** What the two jobs add to what every pet does is what their files say, in their order. */
    @GameTest(template = "floor8", batch = BATCH, timeoutTicks = 100)
    public static void the_lancer_and_the_lumberjack_are_offered_their_work_in_order(GameTestHelper helper) {
        AbstractPet pet = wildPet(helper, new BlockPos(3, STAND, 3));

        helper.assertTrue(offeredBy(holding(pet, Items.TRIDENT)).equals(withWork(WorkData.THROW, WorkData.MELEE,
            WorkData.HUNT_THROW, WorkData.HUNT_MELEE)), "a lancer was not offered throwing, then jabbing, then hunting");
        helper.assertTrue(offeredBy(holding(pet, Items.IRON_AXE)).equals(withWork(WorkData.FELL, WorkData.DELIVER)),
            "a lumberjack was not offered felling and then delivering");
        helper.succeed();
    }

    /** A tree that grew by itself comes down whole into the bag of a lumberjack. */
    @GameTest(template = "floor8", batch = BATCH, timeoutTicks = FELLING_TICKS)
    public static void a_lumberjack_fells_a_tree_that_grew_by_itself_into_its_bag(GameTestHelper helper) {
        BlockPos foot = new BlockPos(5, STAND, 5);
        grow(helper, foot, false);
        AbstractPet pet = holding(worker(helper, new BlockPos(2, STAND, 2)), Items.IRON_AXE);
        pet.setTask(GameTestKit.loggingSlip());
        GameTestKit.putOff(pet, ErrandIds.WANDER);

        helper.succeedWhen(() -> {
            for (int up = 0; up < LOGS; up++) {
                helper.assertBlockNotPresent(Blocks.OAK_LOG, foot.above(up));
            }
            helper.assertTrue(count(pet, Items.OAK_LOG) == LOGS, "the lumberjack has " + count(pet, Items.OAK_LOG)
                + " of the " + LOGS + " logs it felled");
        });
    }

    /**
     * What a player built is left alone: logs with no leaves of their own, and a tree whose leaves a player placed, which are
     * persistent. The pet is watched for as long as it takes to fell a tree and nothing is touched.
     */
    @GameTest(template = "floor16", batch = BATCH, timeoutTicks = LEAVE_IT_TICKS + 100)
    public static void a_lumberjack_leaves_what_a_player_built_standing(GameTestHelper helper) {
        BlockPos pillar = new BlockPos(6, STAND, 4);
        BlockPos planted = new BlockPos(6, STAND, 8);
        for (int up = 0; up < LOGS; up++) {
            helper.setBlock(pillar.above(up), Blocks.OAK_LOG);
        }
        grow(helper, planted, true);
        AbstractPet pet = holding(worker(helper, new BlockPos(3, STAND, 6)), Items.IRON_AXE);
        pet.setTask(GameTestKit.loggingSlip());
        GameTestKit.putOff(pet, ErrandIds.WANDER);

        helper.runAtTickTime(LEAVE_IT_TICKS, () -> {
            for (int up = 0; up < LOGS; up++) {
                helper.assertBlockPresent(Blocks.OAK_LOG, pillar.above(up));
                helper.assertBlockPresent(Blocks.OAK_LOG, planted.above(up));
            }
            helper.assertTrue(!carries(pet, Items.OAK_LOG), "the lumberjack took logs from what a player built");
            helper.succeed();
        });
    }

    /**
     * A lancer that is a throw away from a zombie, and has not been hurt by it, hunts it with its trident and the zombie goes
     * down. However the fight went, the trident is in the pet's hand afterwards and not away: it is never left holding nothing.
     */
    @GameTest(template = "floor16", batch = BATCH, timeoutTicks = FIGHT_TICKS + AFTERWARDS + 100)
    public static void a_lancer_has_its_trident_back_when_the_fight_is_over(GameTestHelper helper) {
        settleWorld(helper.getLevel(), Difficulty.NORMAL, MIDNIGHT);
        AbstractPet pet = holding(ownedPet(helper, new BlockPos(4, STAND, 4)), Items.TRIDENT);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(12, STAND, 4));
        zombie.setNoAi(true);
        zombie.setHealth(1.0F);

        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(!zombie.isAlive(), "the lancer never brought the zombie down"))
            .thenIdle(AFTERWARDS)
            .thenExecute(() -> {
                helper.assertTrue(!pet.isTridentAway(), "the trident is still away from the lancer");
                helper.assertTrue(pet.getMainHandItem().is(Items.TRIDENT), "the lancer has no trident in its hand");
            })
            .thenSucceed();
    }

    /** A small oak with leaves beside its crown, which a player placed if {@code placed}: those are persistent. */
    private static void grow(GameTestHelper helper, BlockPos foot, boolean placed) {
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, placed)
            .setValue(LeavesBlock.DISTANCE, 1);
        for (int up = 0; up < LOGS; up++) {
            helper.setBlock(foot.above(up), Blocks.OAK_LOG);
        }
        helper.setBlock(foot.above(LOGS - 1).east(), leaves);
        helper.setBlock(foot.above(LOGS - 2).west(), leaves);
    }

    private static List<ResourceLocation> offeredBy(AbstractPet pet) {
        return JobWork.errandsOf(pet).stream().map(ErrandType::id).toList();
    }

    /** What every pet considers: the errands everyone does, and then the pastimes everyone may pass the time with. */
    private static List<ResourceLocation> generic() {
        return Stream.concat(Errands.generic().stream(), Errands.pastimes().stream()).map(ErrandType::id).toList();
    }

    private static List<ResourceLocation> withWork(ResourceLocation... work) {
        List<ResourceLocation> all = new ArrayList<>(generic());
        all.addAll(List.of(work));
        return all;
    }
}
