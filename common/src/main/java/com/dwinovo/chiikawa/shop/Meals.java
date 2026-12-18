package com.dwinovo.chiikawa.shop;

import com.dwinovo.chiikawa.init.InitTag;
import java.util.List;
import java.util.Optional;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/**
 * What a hungry pet eats and what it would buy to eat: the one place that says what counts as a meal, which is
 * whatever the {@code chiikawa:entity_tame_foods} item tag names that the game can also eat: an item with no food of
 * its own, such as a cake, which is set down and not eaten, is no meal however it came to be in the tag. What a pet
 * buys, carries and eats is decided here and only here, so it never pays for what it cannot then eat.
 *
 * <p>Pure apart from {@link #eatOne}, which takes a meal out of a bag: asking what a pet could eat, or buy to eat,
 * changes nothing, so that it can be asked while a pet is only deciding.
 */
public final class Meals {
    private Meals() {
    }

    /** @return whether a stack is a meal for a pet: in the tame foods tag, and food the game lets one eat */
    public static boolean isMeal(ItemStack stack) {
        return !stack.isEmpty() && stack.is(InitTag.ENTITY_TAME_FOODS) && stack.getItem().isEdible();
    }

    /**
     * @return how many points of a hunger bar the meal fills, which is what the game says the food is worth, as it is to
     *     a player; two for a meal the game does not count as food, which a pet still enjoys
     */
    public static int nutrition(ItemStack stack) {
        FoodProperties food = stack.getItem().getFoodProperties();
        return food != null ? Math.max(1, food.getNutrition()) : 2;
    }

    /** @return how many meals the holder has on it */
    public static int carried(Container container) {
        return Payment.count(container, Meals::isMeal);
    }

    /**
     * Takes one meal out of the holder.
     *
     * @return the meal that was eaten, or nothing when there was none
     */
    public static ItemStack eatOne(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (isMeal(stack)) {
                ItemStack eaten = stack.copy();
                eaten.setCount(1);
                stack.shrink(1);
                if (stack.isEmpty()) {
                    container.setItem(slot, ItemStack.EMPTY);
                }
                container.setChanged();
                return eaten;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * @param catalog what the shop deals in
     * @param money what the pet has to spend
     * @return whether the shop has a meal on the shelf that the money pays for
     */
    public static boolean affordable(ShopCatalog catalog, int money) {
        return !best(catalog, money).isEmpty();
    }

    /**
     * @param catalog what the shop deals in
     * @param money what the pet has to spend
     * @param random where it chooses between meals that cost the same
     * @return the meal that fills the most of the bar for the money, of those it can pay for, a hungry pet being in no
     *     mood to choose by taste; nothing when there is none
     */
    public static Optional<ShopCatalog.Entry> bestMeal(ShopCatalog catalog, int money, RandomSource random) {
        return bestMeal(catalog, money, 0, random);
    }

    /**
     * @param catalog what the shop deals in
     * @param money what the pet has to spend
     * @param needed how many points of the bar one meal has to fill to end the hunger, or 0 for no such need: a meal that
     *     does is bought over one that would leave the pet hungry and sending it for the next, when the money pays for one
     * @param random where it chooses between meals that are as good
     * @return the best meal it can pay for by that, or nothing when there is none
     */
    public static Optional<ShopCatalog.Entry> bestMeal(ShopCatalog catalog, int money, int needed, RandomSource random) {
        List<ShopCatalog.Entry> best = best(catalog, money, needed);
        return best.isEmpty() ? Optional.empty() : Optional.of(best.get(random.nextInt(best.size())));
    }

    /** @return the meals on the shelf that fill the most per coin of those the money pays for, in the shop's order */
    private static List<ShopCatalog.Entry> best(ShopCatalog catalog, int money) {
        return best(catalog, money, 0);
    }

    private static List<ShopCatalog.Entry> best(ShopCatalog catalog, int money, int needed) {
        List<ShopCatalog.Entry> meals = catalog.onSale().stream()
            .filter(entry -> isMeal(new ItemStack(entry.item())) && entry.buy() <= money)
            .toList();
        if (meals.isEmpty()) {
            return List.of();
        }
        List<ShopCatalog.Entry> filling = needed > 0
            ? meals.stream().filter(entry -> nutrition(new ItemStack(entry.item())) >= needed).toList()
            : List.of();
        List<ShopCatalog.Entry> pool = filling.isEmpty() ? meals : filling;
        double most = pool.stream().mapToDouble(Meals::value).max().orElseThrow();
        return pool.stream().filter(entry -> value(entry) == most).toList();
    }

    /** @return how many points of the bar a coin of the entry's price buys */
    private static double value(ShopCatalog.Entry entry) {
        return (double) nutrition(new ItemStack(entry.item())) * entry.count() / Math.max(1, entry.buy());
    }
}
