package com.dwinovo.chiikawa.command;

import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.brain.errand.view.LivePetView;
import com.dwinovo.chiikawa.shop.Meals;
import com.dwinovo.chiikawa.shop.Wallet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.GlobalPos;

/**
 * What {@code /chiikawa debug hunger} says about the pet being looked at: where its bar stands against the lines hunger is
 * decided by, what it carries to eat or pay with, and what its hunger therefore makes of it. The errands that were left
 * out, and whether it was for a rest, are the ones {@code /chiikawa debug intent} lists, as {@code resting}, {@code no_food},
 * {@code has_slip}, {@code no_slip} or {@code higher_priority}; this says why the hunger side of them is what it is.
 */
final class HungerReport {
    private HungerReport() {
    }

    static List<String> of(AbstractPet pet) {
        List<String> lines = new ArrayList<>();
        LivePetView view = LivePetView.of(pet);
        lines.add("bar " + pet.foodLevel() + "/" + AbstractPet.MAX_FOOD + " (" + pet.hungerLevel() + "), one point every "
            + AbstractPet.FOOD_DECAY_TICKS + "t");
        lines.add("hungry " + yes(pet.isHungry()) + " (at " + AbstractPet.HUNGRY_AT + " or below), well fed "
            + yes(pet.isWellFed()) + " (at " + AbstractPet.MEAL_TARGET + " or above)");
        lines.add("in the bag: " + Meals.carried(pet.getBackpack()) + " meals, " + Wallet.count(pet.getBackpack()) + " coins");
        lines.add("a shop in reach whose meal the coins pay for: " + view.foodShop().map(HungerReport::where).orElse("none"));
        lines.add("a shop in reach with a meal at any price: " + yes(view.savingForMeal()));
        lines.add("needs to earn (work and slips score higher): " + yes(view.needsToEarn()));
        lines.add("slip: " + pet.getTask().map(task -> task.type() + " " + task.progress() + "/" + task.target())
            .orElse("none"));
        lines.add("eager (from a dish, not from meals): " + yes(pet.isEager()) + ", " + pet.eagerTicksLeft() + "t left");
        lines.add("takes its ease (well fed, no slip): " + yes(pet.isWellFed() && pet.getTask().isEmpty()));
        return lines;
    }

    private static String where(GlobalPos pos) {
        return pos.pos().toShortString();
    }

    private static String yes(boolean value) {
        return value ? "yes" : "no";
    }
}
