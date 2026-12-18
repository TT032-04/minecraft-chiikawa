package com.dwinovo.chiikawa.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.init.InitTag;
import com.dwinovo.chiikawa.testing.FixedRandom;
import com.dwinovo.chiikawa.testing.TestTags;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * What a pet counts as a meal, and which one a hungry pet buys: only what it can then eat, and, of those, one that ends
 * the hunger before one that would leave it hungry.
 */
class MealsTest {
    /** Not food, though a pack or a mod may have put it in the tame foods tag: it is set down or used, never eaten. */
    private static final Item NOT_FOOD = Items.STICK;
    private static final Item SMALL = Items.SWEET_BERRIES;
    private static final Item BIG = Items.COOKED_BEEF;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (Item item : List.of(NOT_FOOD, SMALL, BIG)) {
            TestTags.bind(item.builtInRegistryHolder(), InitTag.ENTITY_TAME_FOODS);
        }
    }

    @AfterAll
    static void release() {
        for (Item item : List.of(NOT_FOOD, SMALL, BIG)) {
            TestTags.bind(item.builtInRegistryHolder(), null);
        }
    }

    @Test
    void aCakeIsNotFoodAPetCanEat() {
        assertFalse(Items.CAKE.isEdible(), "the cake is a block that is set down, and has no food of its own");
        assertFalse(Meals.isMeal(new ItemStack(Items.CAKE)));
    }

    @Test
    void anItemInTheTagThatIsNotFoodIsNoMeal() {
        assertFalse(Meals.isMeal(new ItemStack(NOT_FOOD)), "what cannot be eaten is no meal for being in the tag");
        assertTrue(Meals.isMeal(new ItemStack(SMALL)));
        assertTrue(Meals.isMeal(new ItemStack(BIG)));
    }

    @Test
    void aBagWithOnlyWhatCannotBeEatenHasNoMealAndNothingIsTakenOut() {
        SimpleContainer bag = new SimpleContainer(3);
        bag.setItem(0, new ItemStack(NOT_FOOD, 4));
        bag.setItem(1, new ItemStack(BIG, 2));

        assertEquals(2, Meals.carried(bag), "only the food counts");
        assertEquals(BIG, Meals.eatOne(bag).getItem(), "the pet eats the food and leaves the rest in the bag");
        assertEquals(4, bag.getItem(0).getCount());
    }

    @Test
    void aShopThatSellsOnlyWhatCannotBeEatenHasNoMealForThePet() {
        ShopCatalog shop = new ShopCatalog(List.of(new ShopCatalog.Entry(NOT_FOOD, 1, 0)));

        assertFalse(Meals.affordable(shop, 10));
        assertEquals(Optional.empty(), Meals.bestMeal(shop, 10, FixedRandom.ints(0)));
    }

    @Test
    void whatCannotBeEatenIsNotBoughtEvenWhenItWouldBeTheBestValue() {
        // As food of no value of its own it would count for two points a coin, more than the beef's.
        ShopCatalog shop = new ShopCatalog(List.of(
            new ShopCatalog.Entry(NOT_FOOD, 1, 0),
            new ShopCatalog.Entry(BIG, 6, 0)));

        assertEquals(Optional.of(BIG), Meals.bestMeal(shop, 6, FixedRandom.ints(0)).map(ShopCatalog.Entry::item));
    }

    @Test
    void aMealThatEndsTheHungerIsBoughtOverOneThatWouldLeaveThePetHungry() {
        // The berries are the better value, two points a coin against the beef's one and a third.
        ShopCatalog shop = new ShopCatalog(List.of(
            new ShopCatalog.Entry(SMALL, 1, 0),
            new ShopCatalog.Entry(BIG, 6, 0)));

        assertEquals(Optional.of(SMALL), Meals.bestMeal(shop, 6, FixedRandom.ints(0)).map(ShopCatalog.Entry::item),
            "with no need, by value");
        assertEquals(Optional.of(SMALL), Meals.bestMeal(shop, 6, 2, FixedRandom.ints(0)).map(ShopCatalog.Entry::item),
            "the berries fill what is needed, so the better value stays");
        assertEquals(Optional.of(BIG), Meals.bestMeal(shop, 6, 5, FixedRandom.ints(0)).map(ShopCatalog.Entry::item),
            "the berries would leave it hungry, and the beef would not");
    }

    @Test
    void whenNoMealEndsTheHungerThePetStillBuysWhatItsMoneyPaysFor() {
        ShopCatalog shop = new ShopCatalog(List.of(new ShopCatalog.Entry(SMALL, 1, 0), new ShopCatalog.Entry(BIG, 6, 0)));

        assertEquals(Optional.of(SMALL), Meals.bestMeal(shop, 3, 5, FixedRandom.ints(0)).map(ShopCatalog.Entry::item),
            "the beef is dearer than its money, and a hungry pet does not go without for it");
    }
}
