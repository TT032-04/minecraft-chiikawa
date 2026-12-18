package com.dwinovo.chiikawa.entity.brain.errand.step;

import com.dwinovo.chiikawa.block.ShopBlockEntity;
import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.brain.errand.run.Handle;
import com.dwinovo.chiikawa.entity.brain.errand.run.Step;
import com.dwinovo.chiikawa.entity.brain.errand.run.StepStatus;
import com.dwinovo.chiikawa.init.InitBlockEntities;
import com.dwinovo.chiikawa.shop.Meals;
import com.dwinovo.chiikawa.shop.ShopCatalog;
import com.dwinovo.chiikawa.shop.Wallet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * Buys a hearty meal at the counter the pet stands by, for a pet that has been paid and is not yet hungry: meal after
 * meal, each the best the money pays for, until the bar is at {@link AbstractPet#HEARTY_TARGET}, or
 * {@link AbstractPet#HEARTY_MAX_BUYS} have been bought, or the money left would be less than the
 * {@link AbstractPet#HEARTY_RESERVE} it keeps back. {@link BuyFood}, which a hungry pet buys with, is not changed.
 *
 * <p>Done in the tick it buys, so all of it is paid and eaten in one go. A bundle is eaten one at a time and the rest
 * goes into the bag, as it does for {@link BuyFood}. Gives up only when not one meal could be bought.
 */
public final class BuyHeartyFood implements Step {
    private final BlockPos counter;

    /** @param counter the shop's block */
    public BuyHeartyFood(BlockPos counter) {
        this.counter = counter;
    }

    @Override
    public void begin(Handle handle) {
    }

    @Override
    public StepStatus tick(Handle handle) {
        AbstractPet pet = LiveHandle.of(handle).pet();
        if (!(pet.level() instanceof ServerLevel level)) {
            return StepStatus.gaveUp("gone");
        }
        Optional<ShopBlockEntity> shop = level.isLoaded(counter)
            ? level.getBlockEntity(counter, InitBlockEntities.SHOP.get()) : Optional.empty();
        if (shop.isEmpty()) {
            return StepStatus.gaveUp("gone");
        }
        // Whatever comes of the trip, the wages that put it in mind are spent, so one payday is one trip.
        pet.heartyMealBegun();
        int bought = 0;
        while (bought < AbstractPet.HEARTY_MAX_BUYS && pet.foodLevel() < AbstractPet.HEARTY_TARGET) {
            int spare = Wallet.count(pet.getBackpack()) - AbstractPet.HEARTY_RESERVE;
            Optional<ShopCatalog.Entry> wanted = spare > 0
                ? Meals.bestMeal(shop.get().catalog(), spare, pet.getRandom()) : Optional.empty();
            if (wanted.isEmpty()) {
                break;
            }
            ShopCatalog.Entry entry = wanted.get();
            if (!Wallet.pay(pet.getBackpack(), entry.buy())) {
                break;
            }
            int left = entry.count() - 1;
            if (left > 0) {
                ItemStack remainder = pet.pockets().stow(new ItemStack(entry.item(), left));
                if (!remainder.isEmpty()) {
                    pet.spawnAtLocation(remainder);
                }
            }
            Eat.consume(handle, level, pet, new ItemStack(entry.item(), 1));
            bought++;
        }
        return bought > 0 ? StepStatus.DONE : StepStatus.gaveUp("nothing_to_buy");
    }
}
