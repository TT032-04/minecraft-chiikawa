package com.dwinovo.chiikawa.shop;

import com.dwinovo.chiikawa.init.InitTag;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * What a hungry pet eats and what it would buy to eat: the one place that says what counts as a meal, which is
 * whatever the {@code chiikawa:tame_foods} item tag names, the same things an owner may feed a pet by hand.
 *
 * <p>Pure apart from {@link #eatOne}, which takes a meal out of a bag: asking what a pet could eat, or buy to eat,
 * changes nothing, so that it can be asked while a pet is only deciding.
 */
public final class Meals {
    private Meals() {
    }

    /** @return whether a stack is a meal for a pet */
    public static boolean isMeal(ItemStack stack) {
        return !stack.isEmpty() && stack.is(InitTag.ENTITY_TAME_FOODS);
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
        return !cheapest(catalog, money).isEmpty();
    }

    /**
     * @param catalog what the shop deals in
     * @param money what the pet has to spend
     * @param random where it chooses between meals that cost the same
     * @return the cheapest meal it can pay for, a hungry pet being in no mood to choose; nothing when there is none
     */
    public static Optional<ShopCatalog.Entry> cheapestMeal(ShopCatalog catalog, int money, RandomSource random) {
        List<ShopCatalog.Entry> cheapest = cheapest(catalog, money);
        return cheapest.isEmpty() ? Optional.empty() : Optional.of(cheapest.get(random.nextInt(cheapest.size())));
    }

    /** @return the meals on the shelf that cost the least of those the money pays for, in the shop's order */
    private static List<ShopCatalog.Entry> cheapest(ShopCatalog catalog, int money) {
        List<ShopCatalog.Entry> meals = catalog.onSale().stream()
            .filter(entry -> isMeal(new ItemStack(entry.item())) && entry.buy() <= money)
            .toList();
        if (meals.isEmpty()) {
            return List.of();
        }
        int least = meals.stream().min(Comparator.comparingInt(ShopCatalog.Entry::buy)).orElseThrow().buy();
        return meals.stream().filter(entry -> entry.buy() == least).toList();
    }
}
