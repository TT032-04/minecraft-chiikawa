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
 * Buys the meal that fills the most of the bar for the money, of those the pet's money pays for, at the counter it
 * stands by, and eats it there and then. Unlike {@link Buy}, which buys what the pet fancies, this buys what a hungry pet
 * needs: it does not weigh what it likes, nor save up for something dearer. It buys only what {@link Meals#isMeal} says a
 * pet can eat, and a meal that alone ends the hunger over one that would leave the pet hungry, when its money pays for one.
 * A bundle (several for the price) is eaten one at a time: the rest goes into the bag.
 *
 * <p>Done in the tick it buys, so the money is paid and the meal eaten, or neither happened. Gives up if the shop is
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
        int needed = AbstractPet.HUNGRY_AT + 1 - pet.foodLevel();
        Optional<ShopCatalog.Entry> wanted = Meals.bestMeal(shop.get().catalog(), Wallet.count(pet.getBackpack()),
            needed, pet.getRandom());
        if (wanted.isEmpty()) {
            return StepStatus.gaveUp("nothing_to_buy");
        }
        ShopCatalog.Entry entry = wanted.get();
        if (!Wallet.pay(pet.getBackpack(), entry.buy())) {
            return StepStatus.gaveUp("cannot_pay");
        }
        ItemStack meal = new ItemStack(entry.item(), 1);
        int left = entry.count() - 1;
        if (left > 0) {
            ItemStack remainder = pet.pockets().stow(new ItemStack(entry.item(), left));
            if (!remainder.isEmpty()) {
                pet.spawnAtLocation(remainder);
            }
        }
        Eat.consume(handle, level, pet, meal);
        return StepStatus.DONE;
    }
}
