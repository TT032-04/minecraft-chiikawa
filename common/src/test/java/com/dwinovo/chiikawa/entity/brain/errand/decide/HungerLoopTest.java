package com.dwinovo.chiikawa.entity.brain.errand.decide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.data.WorkData;
import com.dwinovo.chiikawa.entity.brain.constraint.PetAnchor;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandIds;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandSettings;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandType;
import com.dwinovo.chiikawa.entity.brain.errand.Plan;
import com.dwinovo.chiikawa.entity.brain.errand.impl.EatErrand;
import com.dwinovo.chiikawa.entity.brain.errand.rest.RestLedger;
import com.dwinovo.chiikawa.entity.brain.errand.run.Running;
import com.dwinovo.chiikawa.entity.brain.errand.view.PerceivedTargets;
import com.dwinovo.chiikawa.entity.brain.errand.view.PetView;
import com.dwinovo.chiikawa.entity.brain.personality.IdleHabits;
import com.dwinovo.chiikawa.entity.brain.personality.Personality;
import com.dwinovo.chiikawa.testing.FixedRandom;
import com.dwinovo.chiikawa.testing.TestAnchors;
import com.dwinovo.chiikawa.testing.TestErrands;
import com.dwinovo.chiikawa.testing.TestRests;
import com.dwinovo.chiikawa.testing.TestTargets;
import com.dwinovo.chiikawa.testing.TestView;
import com.dwinovo.chiikawa.task.PetTask;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The loop a pet lives by when it is hungry, in the parts that need no world: it eats what is in its bag, and goes to a shop
 * for a meal when there is none, and earns the coin for it only when there is a shop to spend it at; it is taken off what it
 * is doing for either, and a hungry pet goes shopping for nothing else. The pet's side, the buying and the eating, is the
 * game tests'.
 */
class HungerLoopTest {
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(
        ResourceKey.createRegistryKey(new ResourceLocation("dimension")),
        new ResourceLocation("overworld"));
    private static final GlobalPos HOME = GlobalPos.of(OVERWORLD, new BlockPos(0, 64, 0));
    private static final PetAnchor FREE = TestAnchors.free(HOME);
    private static final RestLedger NO_RESTS = TestRests.noRests();
    private static final Permits ALL = category -> true;
    private static final int NONE = Integer.MIN_VALUE;
    private static final int WORKING = 50;
    private static final IdleHabits PAUSE_ONLY = new IdleHabits(new IdleHabits.Glance(0, 5.0F, new InclusiveRange<>(45, 45)),
        new IdleHabits.Glance(0, 5.0F, new InclusiveRange<>(45, 45)), 0, new IdleHabits.Pause(1, new InclusiveRange<>(30, 60)));

    @BeforeAll
    static void shippedSettings() {
        TestErrands.load();
    }

    private static GlobalPos east(int blocks) {
        return GlobalPos.of(OVERWORLD, HOME.pos().east(blocks));
    }

    /** A pet that is not hungry and has nothing to be hungry about. */
    private static TestView fed() {
        return TestView.at(HOME, FREE).personality(new Personality(Map.of(), Map.of(), 0.0F, List.of(), List.of(), PAUSE_ONLY, Map.of()));
    }

    private static PerceivedTargets cropToHarvest() {
        return TestTargets.of(Optional.empty(), Optional.of(east(1)), Optional.empty(), Optional.empty(), Optional.empty(),
            Optional.empty(), Optional.empty());
    }

    private static List<ErrandType<?, ?>> offered(ResourceLocation... ids) {
        return java.util.Arrays.stream(ids).<ErrandType<?, ?>>map(TestErrands::errand).toList();
    }

    /** @return what the errand starts with: {@code startable}, or why not */
    private static String verdict(ResourceLocation id, PetView view) {
        DecisionTrace trace = new DecisionTrace();
        ErrandSettings<?> settings = ErrandSettings.of(id).orElseThrow();
        boolean admitted = Admission.of(TestErrands.errand(id), settings, view, ALL, NO_RESTS, 0L, trace).isPresent();
        return admitted ? DecisionTrace.STARTABLE : trace.lines().get(0).verdict();
    }

    private static boolean wantsToGoOn(ResourceLocation id, Plan plan, PetView view) {
        Running running = new Running(TestErrands.errand(id), plan, ErrandSettings.of(id).orElseThrow(), 0, 0L, Set.of());
        return Continuation.endOf(running, true, view, ALL).isEmpty();
    }

    private static Map<ResourceLocation, Float> scores(List<ErrandType<?, ?>> errands, PetView view) {
        DecisionTrace trace = new DecisionTrace();
        Decision.decide(errands, view, ALL, NO_RESTS, NONE, null, 1000L, trace);
        Map<ResourceLocation, Float> scores = new HashMap<>();
        trace.lines().forEach(line -> line.score().ifPresent(score -> scores.put(line.errand(), score)));
        return scores;
    }

    // ---- eating ------------------------------------------------------------------

    @Test
    void aPetThatIsNotHungryDoesNotSetAboutEating() {
        assertEquals("intent.chiikawa.fail.not_hungry", verdict(ErrandIds.EAT, fed().foodShop(east(5))));
        assertEquals(List.of(), TestErrands.offers(ErrandIds.EAT, fed().foodShop(east(5))));
    }

    @Test
    void aHungryPetEatsWhatIsInItsBagAndDoesNotGoToAShop() {
        EatErrand.Meal meal = (EatErrand.Meal) TestErrands.planOf(ErrandIds.EAT, fed().hungryWithMeal().foodShop(east(5)));
        assertEquals(Optional.empty(), meal.shop(), "a meal in the bag is eaten before a shop is thought of");
    }

    @Test
    void aHungryPetWithNothingToEatAndMoneyGoesToTheShop() {
        EatErrand.Meal meal = (EatErrand.Meal) TestErrands.planOf(ErrandIds.EAT, fed().hungryWithNoMeal().foodShop(east(5)));
        assertEquals(Optional.of(east(5)), meal.shop());
    }

    @Test
    void aHungryPetWithNeitherMealNorShopDoesNothingAboutItAndIsNotTakenToTheShop() {
        TestView view = fed().hungryWithNoMeal();
        assertEquals(List.of(), TestErrands.offers(ErrandIds.EAT, view));
        assertEquals("intent.chiikawa.fail.no_food", verdict(ErrandIds.EAT, view));
    }

    @Test
    void theMealGoesOnWhileThePetIsHungryAndHasAWayToEatAndStopsWhenItHasNone() {
        TestView withMeal = fed().hungryWithMeal();
        Plan fromBag = TestErrands.planOf(ErrandIds.EAT, withMeal);
        assertTrue(wantsToGoOn(ErrandIds.EAT, fromBag, withMeal));
        assertFalse(wantsToGoOn(ErrandIds.EAT, fromBag, fed()), "a pet that is fed no longer sets about it");
        assertFalse(wantsToGoOn(ErrandIds.EAT, fromBag, fed().hungryWithNoMeal()), "a bag somebody emptied is no way to eat");

        TestView withShop = fed().hungryWithNoMeal().foodShop(east(5));
        Plan toShop = TestErrands.planOf(ErrandIds.EAT, withShop);
        assertTrue(wantsToGoOn(ErrandIds.EAT, toShop, withShop));
        assertFalse(wantsToGoOn(ErrandIds.EAT, toShop, fed().hungryWithNoMeal()), "a shop the money no longer pays at is no way to eat");
    }

    // ---- earning ------------------------------------------------------------------

    @Test
    void aPetEarnsOnlyForAMealItCannotPayForAtAShopItWouldEatAt() {
        assertTrue(fed().hungryWithNoMeal().needsToEarn(), "hungry, nothing to eat, and a shop to save for");
        assertFalse(fed().hungryWithNoMeal().noShopToSaveFor().needsToEarn(), "no shop with food: earning would not feed it");
        assertFalse(fed().hungryWithMeal().needsToEarn(), "it has a meal");
        assertFalse(fed().hungryWithNoMeal().foodShop(east(5)).needsToEarn(), "it can pay for a meal now");
        assertFalse(fed().needsToEarn(), "it is not hungry");
    }

    @Test
    void hungerOnlyRaisesWhatEarnsWhenThereIsAShopToEarnFor() {
        List<ErrandType<?, ?>> work = offered(WorkData.HARVEST);
        TestView crop = fed().targets(cropToHarvest());
        float rested = scores(work, crop).get(WorkData.HARVEST);

        assertEquals(rested + Decision.HUNGER_BONUS, scores(work, crop.hungryWithNoMeal()).get(WorkData.HARVEST), 1.0E-4F,
            "a hungry pet that cannot eat is keener to work");
        assertEquals(rested, scores(work, crop.noShopToSaveFor()).get(WorkData.HARVEST), 1.0E-4F,
            "with no shop to spend it at, hunger is no reason to work");
        assertEquals(rested, scores(work, fed().targets(cropToHarvest()).hungryWithMeal()).get(WorkData.HARVEST), 1.0E-4F,
            "a pet that has something to eat has nothing to earn");
    }

    // ---- taking its ease -------------------------------------------------------------

    private static final PetTask SLIP = new PetTask(new ResourceLocation("chiikawa", "weeding"),
        new ResourceLocation("chiikawa", "farmer"), WorkData.WEED_PULLED, PetTask.NO_ICON, 8,
        new ResourceLocation("chiikawa", "pet_task/weeding"), 0);

    @Test
    void aWellFedPetWithNoSlipTakesItsEaseAmongTheThingsItDoesWithIdleTime() {
        List<ErrandType<?, ?>> idle = offered(ErrandIds.WANDER);
        float base = scores(idle, fed()).get(ErrandIds.WANDER);

        assertEquals(base + Decision.RELAXED_BONUS, scores(idle, fed().wellFedBar()).get(ErrandIds.WANDER), 1.0E-4F,
            "a well fed pet with no slip is keener to idle");
        assertEquals(base, scores(idle, fed().wellFedBar().slip(SLIP)).get(ErrandIds.WANDER), 1.0E-4F,
            "a pet that carries a slip has no ease to take, however well fed");
    }

    @Test
    void beingWellFedLeavesWhatThePetDoesToEarnAloneAndWorkStaysAboveIdling() {
        List<ErrandType<?, ?>> work = offered(WorkData.HARVEST);
        TestView crop = fed().targets(cropToHarvest());
        assertEquals(scores(work, crop).get(WorkData.HARVEST), scores(work, crop.wellFedBar()).get(WorkData.HARVEST), 1.0E-4F,
            "ease is not taken out of what work scores");
        assertTrue(ErrandSettings.of(WorkData.HARVEST).orElseThrow().priority() > ErrandSettings.of(ErrandIds.WANDER).orElseThrow()
            .priority(), "ease only weighs idling against idling: work is a higher priority, whatever the scores");
    }

    // ---- what comes first ----------------------------------------------------------

    @Test
    void eatingIsRankedAboveTheWorkAndTheShoppingItInterrupts() {
        int eating = ErrandSettings.of(ErrandIds.EAT).orElseThrow().priority();
        for (ResourceLocation id : List.of(WorkData.HARVEST, WorkData.PLANT, WorkData.DELIVER, WorkData.MELEE, ErrandIds.SHOP,
            ErrandIds.TAKE_TASK, ErrandIds.WANDER)) {
            assertTrue(eating > ErrandSettings.of(id).orElseThrow().priority(), "eating is not above " + id);
        }
    }

    @Test
    void aHungryPetIsTakenOffWorkInProgressToEat() {
        TestView view = fed().hungryWithMeal().targets(cropToHarvest());
        Optional<Decision.Started> started = Decision.decide(offered(WorkData.HARVEST, ErrandIds.EAT), view, ALL, NO_RESTS, WORKING,
            FixedRandom.floats(), 1000L, null);
        assertEquals(ErrandIds.EAT, started.orElseThrow().type().id());

        TestView notHungry = fed().targets(cropToHarvest());
        assertEquals(Optional.empty(), Decision.decide(offered(WorkData.HARVEST, ErrandIds.EAT), notHungry, ALL, NO_RESTS, WORKING,
            FixedRandom.floats(), 1000L, null), "work in progress goes on for a pet that is not hungry");
    }

    @Test
    void aHungryPetWithAMealEatsBeforeItWorks() {
        TestView view = fed().hungryWithMeal().targets(cropToHarvest());
        Optional<Decision.Started> started = Decision.decide(offered(WorkData.HARVEST, ErrandIds.EAT), view, ALL, NO_RESTS, NONE,
            FixedRandom.floats(), 1000L, null);
        assertEquals(ErrandIds.EAT, started.orElseThrow().type().id(), "the higher priority is first, however the work scores");
    }

    // ---- shopping -------------------------------------------------------------------

    @Test
    void aHungryPetDoesNotGoShoppingForWhatItFancies() {
        assertEquals(DecisionTrace.STARTABLE, verdict(ErrandIds.SHOP, fed().shopWorthVisiting(east(5))));
        assertEquals("intent.chiikawa.fail.higher_priority", verdict(ErrandIds.SHOP, fed().hungryWithNoMeal().shopWorthVisiting(east(5))));
        assertEquals("intent.chiikawa.fail.higher_priority",
            verdict(ErrandIds.SHOP, fed().hungryWithMeal().shopWorthVisiting(east(5))));
    }

    @Test
    void aTripToTheShopIsGivenUpWhenThePetGrowsHungry() {
        TestView before = fed().shopWorthVisiting(east(5));
        Plan trip = TestErrands.planOf(ErrandIds.SHOP, before);
        assertTrue(wantsToGoOn(ErrandIds.SHOP, trip, before));
        assertFalse(wantsToGoOn(ErrandIds.SHOP, trip, fed().hungryWithNoMeal().shopWorthVisiting(east(5))));
    }
}
