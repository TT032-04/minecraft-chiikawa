package com.dwinovo.chiikawa.gametest;

import static com.dwinovo.chiikawa.gametest.GameTestKit.NOON;
import static com.dwinovo.chiikawa.gametest.GameTestKit.count;
import static com.dwinovo.chiikawa.gametest.GameTestKit.settleWorld;
import static com.dwinovo.chiikawa.gametest.GameTestKit.worker;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandIds;
import com.dwinovo.chiikawa.init.InitBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * What a hungry pet does about it, in a world: it eats what is in its bag, or goes to the shop and buys meals and eats them,
 * until its bar is at the target, and no further; and a pet that is not hungry buys no food. What the mind decides in
 * what order is {@code HungerLoopTest}'s; the buying and the eating are this one's.
 */
@GameTestHolder(Constants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HungerLoopGameTests {
    private static final String BATCH = "chiikawa_hunger_loop";
    /** The floor is at y 1 and its blocks start at x and z 1: the template is laid one in. */
    private static final int STAND = 2;
    /** How hungry a pet is that is to eat: well under where it eats at. */
    private static final int HUNGRY = 2;
    /** Coin enough to fill the bar from the bottom at any price the shop asks. */
    private static final int PLENTY = 64;
    /** How long a pet is watched not buying before we call it proof. */
    private static final int LEAVE_IT_TICKS = 400;

    @BeforeBatch(batch = BATCH)
    public static void settle(ServerLevel level) {
        settleWorld(level, Difficulty.NORMAL, NOON);
    }

    /** Pies in the bag: the pet eats two, which bring the bar to the target, and leaves the other two. */
    @GameTest(template = "floor8", batch = BATCH, timeoutTicks = 400)
    public static void a_hungry_pet_eats_from_its_bag_up_to_the_target_and_no_further(GameTestHelper helper) {
        AbstractPet pet = worker(helper, new BlockPos(3, STAND, 3));
        pet.pockets().stow(new ItemStack(Items.PUMPKIN_PIE, 4));
        ErrandScenarios.hungry(pet, HUNGRY);

        helper.succeedWhen(() -> {
            helper.assertTrue(pet.foodLevel() >= AbstractPet.MEAL_TARGET, "the pet's bar is at " + pet.foodLevel()
                + ", under the target");
            helper.assertTrue(count(pet, Items.PUMPKIN_PIE) == 2, "the pet has " + count(pet, Items.PUMPKIN_PIE)
                + " of its 4 pies left, and ate more or less than the bar called for");
        });
    }

    /** Nothing to eat and money in the bag, a shop across the yard: the pet walks there, buys meals and eats them. */
    @GameTest(template = "floor16", batch = BATCH, timeoutTicks = 900)
    public static void a_hungry_pet_with_money_buys_meals_and_eats_them_up_to_the_target(GameTestHelper helper) {
        helper.setBlock(new BlockPos(13, STAND, 4), InitBlocks.SHOP.get());
        AbstractPet pet = worker(helper, new BlockPos(3, STAND, 4));
        pet.pockets().stow(new ItemStack(Items.EMERALD, PLENTY));
        ErrandScenarios.hungry(pet, HUNGRY);

        helper.succeedWhen(() -> {
            helper.assertTrue(count(pet, Items.EMERALD) < PLENTY, "the pet has paid nothing");
            helper.assertTrue(pet.foodLevel() >= AbstractPet.MEAL_TARGET, "the pet's bar is at " + pet.foodLevel()
                + ", under the target, with the money to fill it");
        });
    }

    /** Not hungry, with money and a shop to buy at: a pet that has no use for food buys none. */
    @GameTest(template = "floor16", batch = BATCH, timeoutTicks = LEAVE_IT_TICKS + 100)
    public static void a_pet_that_is_not_hungry_buys_no_food(GameTestHelper helper) {
        helper.setBlock(new BlockPos(13, STAND, 4), InitBlocks.SHOP.get());
        AbstractPet pet = worker(helper, new BlockPos(3, STAND, 4));
        pet.pockets().stow(new ItemStack(Items.EMERALD, PLENTY));
        ErrandScenarios.hungry(pet, AbstractPet.MEAL_TARGET - 3);
        GameTestKit.putOff(pet, ErrandIds.SHOP);

        helper.runAtTickTime(LEAVE_IT_TICKS, () -> {
            helper.assertTrue(count(pet, Items.EMERALD) == PLENTY, "the pet spent money though it was not hungry");
            helper.assertTrue(pet.foodLevel() <= AbstractPet.MEAL_TARGET - 3, "a pet that is not hungry ate");
            helper.succeed();
        });
    }
}
