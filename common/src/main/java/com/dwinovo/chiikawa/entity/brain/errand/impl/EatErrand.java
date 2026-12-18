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
import com.dwinovo.chiikawa.entity.brain.errand.step.BuyHeartyFood;
import com.dwinovo.chiikawa.entity.brain.errand.step.Eat;
import com.dwinovo.chiikawa.entity.brain.errand.step.Goal;
import com.dwinovo.chiikawa.entity.brain.errand.step.WalkTo;
import com.dwinovo.chiikawa.entity.brain.errand.view.PetView;
import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

/**
 * What a hungry pet does about it: eats a meal out of its bag if it has one, and otherwise walks to a shop that has a meal
 * on the shelf the pet's money pays for and its area reaches, buys the meal that fills the most for the money, one that ends
 * the hunger first, and eats it there. A pet with neither a meal nor money, or with no shop to go to, does nothing about it,
 * and nothing happens to it for being hungry: the hunger only makes it keener to earn.
 *
 * <p>It matters as work does, and is scored above it, so that a hungry pet eats before it sets out on the next job; a
 * meal is eaten in the tick it is begun and a trip to the shop is short, so nothing is kept waiting for long. Having
 * eaten, the pet is not hungry again until its bar has run down, unless the meal was too small to lift it out of the hungry
 * line, and then it rests ten seconds before the next, so that one is not eaten on the heels of another. One that found
 * nothing to eat, or could not get there, rests for half a minute so that it does not set off again at once.
 */
public final class EatErrand implements ErrandType<EatErrand.Meal, ErrandTunings.Shop> {
    /**
     * What it set out for.
     *
     * @param shop the shop to buy the meal at, or nothing for a meal that is in the bag already
     * @param hearty whether it is a hearty meal, bought with wages by a pet that is not yet hungry, up to the pet's target
     */
    public record Meal(Optional<GlobalPos> shop, boolean hearty) implements Plan {
        /** A meal for a hungry pet. */
        public Meal(Optional<GlobalPos> shop) {
            this(shop, false);
        }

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
            // Not hungry, but paid and minded to eat well: only ever at a shop, never out of the bag.
            if (view.wantsHeartyMeal()) {
                return view.heartyShop()
                    .map(shop -> Offers.of(Offer.of(new Meal(Optional.of(shop), true))))
                    .orElseGet(() -> Offers.none(Check.fail("no_food")));
            }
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
        if (plan.hearty() && !view.hungry()) {
            return view.wantsHeartyMeal() && view.heartyShop().isPresent() ? Check.OK : Check.fail("not_hungry");
        }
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
            Routine.step(() -> plan.hearty() ? new BuyHeartyFood(shop.pos()) : new BuyFood(shop.pos())));
    }

    @Override
    public RestStore.Kind restStore() {
        return RestStore.shared();
    }
}
