package com.dwinovo.chiikawa.entity.brain.errand.impl;

import com.dwinovo.chiikawa.entity.brain.errand.Check;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandCategory;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandIds;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandSettings;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandTunings;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandType;
import com.dwinovo.chiikawa.entity.brain.errand.Offer;
import com.dwinovo.chiikawa.entity.brain.errand.Offers;
import com.dwinovo.chiikawa.entity.brain.errand.Plan;
import com.dwinovo.chiikawa.entity.brain.errand.rest.RestStore;
import com.dwinovo.chiikawa.entity.brain.errand.run.Routine;
import com.dwinovo.chiikawa.entity.brain.errand.step.BuyFood;
import com.dwinovo.chiikawa.entity.brain.errand.step.Eat;
import com.dwinovo.chiikawa.entity.brain.errand.step.Goal;
import com.dwinovo.chiikawa.entity.brain.errand.step.WalkTo;
import com.dwinovo.chiikawa.entity.brain.errand.view.PetView;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

/**
 * What a hungry pet does about it, from the moment its bar is down to {@link com.dwinovo.chiikawa.entity.AbstractPet#HUNGRY_AT}:
 * eats the meals in its bag if it has any, and only if it has none walks to a shop that has a meal on the shelf the pet's
 * money pays for and its area reaches, and buys and eats there. Either way it goes on until the bar is at
 * {@link com.dwinovo.chiikawa.entity.AbstractPet#MEAL_TARGET} or there is nothing left to eat or buy. A pet with neither a
 * meal nor money, or with no shop to go to, does nothing about it, and nothing happens to it for being hungry: the hunger
 * only makes it keener to earn, and the moment it can pay for a meal this errand starts.
 *
 * <p>It is ranked above work and above going shopping, so that a hungry pet is taken off whatever it is at, a walk to
 * the shop for something it fancies included, to eat first: an equal priority would never interrupt, and a score
 * can be outweighed. Having eaten, the pet is not hungry again until its bar has run down, unless it ran out of meals
 * with the bar still low, and then it rests ten seconds before it looks again. One that found nothing to eat, or could not get
 * there, rests for half a minute so that it does not set off again at once.
 */
public final class EatErrand implements ErrandType<EatErrand.Meal, ErrandTunings.Shop> {
    /**
     * What it set out for.
     *
     * @param shop the shop to buy the meal at, or nothing for a meal that is in the bag already
     */
    public record Meal(Optional<GlobalPos> shop) implements Plan {
        @Override
        public Optional<GlobalPos> destination(PetView view) {
            return shop;
        }
    }

    @Override
    public ResourceLocation id() {
        return ErrandIds.EAT;
    }

    @Override
    public ErrandCategory category() {
        return ErrandCategory.SHOP;
    }

    @Override
    public Codec<ErrandTunings.Shop> tuningCodec() {
        return ErrandTunings.Shop.CODEC;
    }

    @Override
    public Offers<Meal> offers(PetView view, ErrandTunings.Shop tuning) {
        if (!view.hungry()) {
            return Offers.none(Check.fail("not_hungry"));
        }
        if (view.carriesFood()) {
            return Offers.of(Offer.of(new Meal(Optional.empty())));
        }
        return view.foodShop()
            .map(shop -> Offers.of(Offer.of(new Meal(Optional.of(shop)))))
            .orElseGet(() -> Offers.none(Check.fail("no_food")));
    }

    @Override
    public Check stillWanted(Meal plan, PetView view, ErrandTunings.Shop tuning) {
        if (!view.hungry()) {
            return Check.fail("not_hungry");
        }
        boolean hasWayToEat = plan.shop().isPresent() ? view.foodShop().isPresent() : view.carriesFood();
        return hasWayToEat ? Check.OK : Check.fail("no_food");
    }

    @Override
    public Routine routine(Meal plan, ErrandSettings<ErrandTunings.Shop> settings) {
        ErrandTunings.Shop tuning = settings.tuning();
        if (plan.shop().isEmpty()) {
            return Routine.of(Routine.step(Eat::new));
        }
        GlobalPos shop = plan.shop().get();
        return Routine.of(
            Routine.step(() -> new WalkTo(new Goal.Place(shop.pos()), tuning.speed(), tuning.arriveDistance(),
                tuning.buyDistance(), settings.maxTicks(), settings.maxTicks())),
            Routine.step(() -> new BuyFood(shop.pos())));
    }

    @Override
    public RestStore.Kind restStore() {
        return RestStore.shared();
    }
}
