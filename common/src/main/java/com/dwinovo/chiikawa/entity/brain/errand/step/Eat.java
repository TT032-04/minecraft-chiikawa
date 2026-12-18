package com.dwinovo.chiikawa.entity.brain.errand.step;

import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.anim.PetReaction;
import com.dwinovo.chiikawa.entity.brain.errand.run.Handle;
import com.dwinovo.chiikawa.entity.brain.errand.run.Step;
import com.dwinovo.chiikawa.entity.brain.errand.run.StepStatus;
import com.dwinovo.chiikawa.entity.interact.PetInteractHandler;
import com.dwinovo.chiikawa.shop.Meals;
import com.dwinovo.chiikawa.voice.VoiceMoment;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Eats the meals in its own bag, where it stands, until the bar is at {@link AbstractPet#MEAL_TARGET} or the bag has
 * no meal left. Done in the tick it eats, so it is never cut half way: the meals are gone and the pet is as full as they
 * made it, or neither happened. Gives up if the bag has no meal in it after all, which is a bag somebody emptied between
 * the pet deciding and the pet getting to it.
 *
 * <p>What eating does is {@link #consume}, shared with a pet that buys its meal at the counter and eats it there.
 */
public final class Eat implements Step {
    private static final int CRUMBS = 8;

    @Override
    public void begin(Handle handle) {
    }

    @Override
    public StepStatus tick(Handle handle) {
        AbstractPet pet = LiveHandle.of(handle).pet();
        if (!(pet.level() instanceof ServerLevel level)) {
            return StepStatus.gaveUp("gone");
        }
        ItemStack meal = Meals.eatOne(pet.getBackpack());
        if (meal.isEmpty()) {
            return StepStatus.gaveUp("no_food");
        }
        consume(handle, level, pet, meal);
        while (pet.foodLevel() < AbstractPet.MEAL_TARGET) {
            ItemStack next = Meals.eatOne(pet.getBackpack());
            if (next.isEmpty()) {
                break;
            }
            bite(level, pet, next);
        }
        return StepStatus.DONE;
    }

    /**
     * The pet eats this meal, which is not in the bag any more, and is seen and heard to enjoy it: {@link #bite}, and then
     * it is pleased and says so. A pet that goes on to a second meal does not say it again.
     */
    static void consume(Handle handle, ServerLevel level, AbstractPet pet, ItemStack meal) {
        bite(level, pet, meal);
        handle.reaction(PetReaction.HAPPY);
        handle.say(VoiceMoment.SHOP);
    }

    /** The bar fills by what the food is worth, the pet mends what a snack mends if it is hurt, and the meal is heard and seen. */
    static void bite(ServerLevel level, AbstractPet pet, ItemStack meal) {
        pet.restoreFood(Meals.nutrition(meal));
        if (pet.getHealth() < pet.getMaxHealth()) {
            pet.heal(PetInteractHandler.FEED_HEAL);
        }
        level.playSound(null, pet.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.8F, 1.0F);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, meal), pet.getX(), pet.getY() + pet.getBbHeight() * 0.7,
            pet.getZ(), CRUMBS, 0.2, 0.15, 0.2, 0.05);
    }
}
