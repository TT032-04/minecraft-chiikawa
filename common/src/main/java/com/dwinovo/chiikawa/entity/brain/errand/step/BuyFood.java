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
 * Buys meals at the counter it stands by, and eats them there and then, until the bar is at {@link AbstractPet#MEAL_TARGET}
 * or the pet's money pays for no more. Each time it buys the meal that fills the most of the bar for the money, of those
 * the pet's money pays for, and one that alone brings the bar to the target over one that would not, when its money pays
 * for one. Unlike {@link Buy}, which buys what the pet fancies, this buys what a hungry pet needs: it does not weigh what
 * it likes, nor save up for something dearer. It buys only what {@link Meals#isMeal} says a pet can eat. A bundle (several
 * for the price) is eaten one at a time, the rest of it from the bag before anything more is bought.
 *
 * <p>Done in the tick it buys, so each meal is paid for and eaten, or not. Gives up, having bought nothing, if the shop is
 * gone, or has no meal the pet can pay for any more, which is a pet that was spent out on the way.
 */
public final class BuyFood implements Step {
    private final BlockPos counter;

    /** @param counter the shop's block */
    public BuyFood(BlockPos counter) {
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
        int eaten = 0;
        String reason = "nothing_to_buy";
        while (pet.foodLevel() < AbstractPet.MEAL_TARGET) {
            // What is left of a bundle is eaten before anything more is bought.
            ItemStack meal = Meals.eatOne(pet.getBackpack());
            if (meal.isEmpty()) {
                int needed = AbstractPet.MEAL_TARGET - pet.foodLevel();
                Optional<ShopCatalog.Entry> wanted = Meals.bestMeal(shop.get().catalog(),
                    Wallet.count(pet.getBackpack()), needed, pet.getRandom());
                if (wanted.isEmpty()) {
                    break;
                }
                ShopCatalog.Entry entry = wanted.get();
                if (!Wallet.pay(pet.getBackpack(), entry.buy())) {
                    reason = "cannot_pay";
                    break;
                }
                meal = new ItemStack(entry.item(), 1);
                int left = entry.count() - 1;
                if (left > 0) {
                    ItemStack remainder = pet.pockets().stow(new ItemStack(entry.item(), left));
                    if (!remainder.isEmpty()) {
                        pet.spawnAtLocation(remainder);
                    }
                }
            }
            if (eaten == 0) {
                Eat.consume(handle, level, pet, meal);
            } else {
                Eat.bite(level, pet, meal);
            }
            eaten++;
        }
        if (eaten == 0) {
            return StepStatus.gaveUp(reason);
        }
        return StepStatus.DONE;
    }
}
