package com.dwinovo.chiikawa.entity.brain.errand.decide;

import com.dwinovo.chiikawa.entity.brain.errand.Check;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandCategory;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandSettings;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandType;
import com.dwinovo.chiikawa.entity.brain.errand.Offer;
import com.dwinovo.chiikawa.entity.brain.errand.Offers;
import com.dwinovo.chiikawa.entity.brain.errand.Plan;
import com.dwinovo.chiikawa.entity.brain.errand.rest.RestLedger;
import com.dwinovo.chiikawa.entity.brain.errand.rest.RestSpec;
import com.dwinovo.chiikawa.entity.brain.errand.view.PetView;
import com.dwinovo.chiikawa.task.PetTask;
import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * An errand the pet could start now, with the offers that got through: the filter every errand is
 * put through before it competes, and the score it competes with.
 *
 * <p>In order: the directive permits its category, it is not resting, it has something to offer, and
 * what it offers is within the reach of the area the pet acts in. The rule about where a pet goes is
 * asked here and only here, so no errand checks the area itself.
 *
 * @param <P> the shape of the errand's plans
 * @param <T> the shape of its tuning
 */
record Admission<P extends Plan, T>(ErrandType<P, T> type, ErrandSettings<T> settings, List<Offer<P>> offers) {
    /**
     * @param type the errand
     * @param settings its settings, which are those of the same errand
     * @param trace where to note why the errand is out, if somebody is looking
     * @return the errand with its offers, or nothing if it could not start
     */
    @SuppressWarnings("unchecked")
    static <P extends Plan, T> Optional<Admission<P, T>> of(ErrandType<P, T> type, ErrandSettings<?> settings,
            PetView view, Permits permits, RestLedger rests, long now, @Nullable DecisionTrace trace) {
        int priority = settings.priority();
        if (!permits.allows(type.category())) {
            return out(trace, type, priority, DecisionTrace.NOT_PERMITTED);
        }
        if (rests.resting(type.id(), now) && !restIsNotForSlipWork(type, settings, view)) {
            return out(trace, type, priority, DecisionTrace.RESTING);
        }
        T tuning = (T) settings.tuning();
        Offers<P> offers = type.offers(view, tuning);
        if (offers.isEmpty()) {
            if (trace != null) {
                trace.unmet(type.id(), priority, offers.check());
            }
            return Optional.empty();
        }
        List<Offer<P>> unrested = offers.list().stream().filter(offer -> offer.plan().subject()
            .filter(subject -> rests.resting(type.id(), subject, now)).isEmpty()).toList();
        if (unrested.isEmpty()) {
            return out(trace, type, priority, DecisionTrace.RESTING);
        }
        List<Offer<P>> reachable = unrested.stream().filter(offer -> offer.plan().destination(view)
            .filter(destination -> !view.anchor().admits(destination, true)).isEmpty()).toList();
        if (reachable.isEmpty()) {
            return out(trace, type, priority, Check.fail("out_of_reach").reasonKey());
        }
        return Optional.of(new Admission<>(type, (ErrandSettings<T>) settings, reachable));
    }

    private static <P extends Plan, T> Optional<Admission<P, T>> out(@Nullable DecisionTrace trace, ErrandType<P, T> type,
            int priority, String reason) {
        if (trace != null) {
            trace.excluded(type.id(), priority, reason);
        }
        return Optional.empty();
    }

    /**
     * Whether a pet that carries a slip for this errand's work is let past a rest of the errand as a whole. A pet that has
     * fished a session rests from fishing for a while, so that a fisher has a day beyond the water; but one that has a slip
     * for fish still owes it, and idling about the shop with it in hand is not what the slip is for. Only a rest that
     * follows a session is let past: a work that rests the errand as a whole for giving up, as playing music does when there
     * is no one to hear, keeps that rest, so that a pet is not sent to try again every tick.
     */
    private static boolean restIsNotForSlipWork(ErrandType<?, ?> type, ErrandSettings<?> settings, PetView view) {
        boolean carriesSlip = type.workCounter().isPresent() && view.slip().map(PetTask::counter).equals(type.workCounter());
        return carriesSlip && settings.rests().gaveUp().per() != RestSpec.Per.ERRAND;
    }

    /**
     * @return what the pet makes of the errand: its score, raised by {@link Decision#TASK_BONUS} when the pet's slip
     *         counts its work, by {@link Decision#EAGER_BONUS} when it is work and the pet is keen, and by
     *         {@link Decision#HUNGER_BONUS} when it is a way to earn and the pet is hungry with nothing to eat, weighted
     *         by the pet's personality for this part of the day
     */
    Scored scored(PetView view) {
        boolean carriesSlip = type.workCounter().isPresent() && view.slip().map(PetTask::counter).equals(type.workCounter());
        boolean keen = view.eager()
            && (type.category() == ErrandCategory.WORK || type.category() == ErrandCategory.FORAGE);
        boolean earning = view.needsToEarn() && (type.category() == ErrandCategory.WORK
            || type.category() == ErrandCategory.FORAGE || type.category() == ErrandCategory.TAKE_TASK);
        float score = (type.score(offers.get(0).plan(), view, settings)
            + (carriesSlip ? Decision.TASK_BONUS : 0.0F)
            + (keen ? Decision.EAGER_BONUS : 0.0F)
            + (earning ? Decision.HUNGER_BONUS : 0.0F))
            * view.personality().multiplier(type.id(), view.phase());
        return new Scored(type.id(), settings.priority(), score, offers.stream().map(Offer::weight).toList());
    }
}
