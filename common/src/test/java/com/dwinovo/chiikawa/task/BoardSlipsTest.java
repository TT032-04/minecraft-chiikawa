package com.dwinovo.chiikawa.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.data.WorkData;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.valueproviders.UniformInt;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BoardSlipsTest {
    private static final ResourceLocation FARMER = id("farmer");
    private static final ResourceLocation MUSICIAN = id("musician");
    private static final ResourceLocation FENCER = id("fencer");
    private static final UUID PET = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final long NOON = 6000L;
    private static final long NOW = 100_000L;
    private static final BoardSlot.Claim TAKER = new BoardSlot.Claim("Usagi", "Dwinovo");
    /** A pet that may take any slip: one no slip asks a licence of. */
    private static final Predicate<PetTask> ANY_SLIP = slip -> true;
    /** Three slips a day, one more a level: the rolls below count on nothing else. */
    private static final BoardLevels LEVELS = new BoardLevels(List.of(
        new BoardLevels.Level(3, 0), new BoardLevels.Level(4, 16), new BoardLevels.Level(5, 32)));

    /** Six levels, as the mod's own: enough for every difficulty to have been opened up. */
    private static final BoardLevels MANY_LEVELS = new BoardLevels(List.of(
        new BoardLevels.Level(4, 0), new BoardLevels.Level(4, 16), new BoardLevels.Level(5, 32),
        new BoardLevels.Level(6, 48), new BoardLevels.Level(7, 72), new BoardLevels.Level(8, 96)));

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // ---- rolling ---------------------------------------------------------------

    @Test
    void sameBoardAndDayRollsTheSameSlipsForEveryone() {
        long seed = BoardSlips.seed(42L, 7L, new BlockPos(10, 64, -3));
        List<BoardSlot> first = BoardSlips.roll(seed, types(), LEVELS, BoardLevels.FIRST_LEVEL);

        assertEquals(LEVELS.slipsAt(BoardLevels.FIRST_LEVEL), first.size());
        assertEquals(first, BoardSlips.roll(seed, types(), LEVELS, BoardLevels.FIRST_LEVEL));
        first.forEach(slot -> assertTrue(slot.openTo(PET, NOW)));
    }

    @Test
    void anotherDayOrBoardRollsOtherwise() {
        BlockPos pos = new BlockPos(10, 64, -3);
        List<BoardSlot> today = BoardSlips.roll(BoardSlips.seed(42L, 7L, pos), types(), LEVELS, BoardLevels.FIRST_LEVEL);

        assertTrue(LongStream.rangeClosed(8L, 20L)
            .anyMatch(day -> !BoardSlips.roll(BoardSlips.seed(42L, day, pos), types(), LEVELS, BoardLevels.FIRST_LEVEL)
                .equals(today)));
        assertNotEquals(BoardSlips.seed(42L, 7L, pos), BoardSlips.seed(42L, 7L, pos.east()));
    }

    /**
     * A board's slips say nothing about its neighbours'. Among a patch of boards, a day
     * that comes up on one board in sixteen — every slip mushroom picking — is missing from
     * the whole patch about as seldom as it would be from boards far apart. While alike
     * seeds went into the game's random numbers unstirred, boards near one another rolled
     * alike, and whole patches went without it four times as often.
     */
    @Test
    void aPatchOfBoardsRollsAsBoardsFarApartWould() {
        ResourceLocation rare = id("mushroom_picking");
        int worlds = 2_000;
        int wide = 7;
        int deep = 13;
        double oneBoard = Math.pow(2.0 / 5.0, LEVELS.slipsAt(BoardLevels.FIRST_LEVEL));
        double expected = worlds * Math.pow(1 - oneBoard, wide * deep);
        // Worlds and places as a game's are: any seed, anywhere.
        Random worldsAndPlaces = new Random(1L);
        int without = 0;
        for (int w = 0; w < worlds; w++) {
            long world = worldsAndPlaces.nextLong();
            BlockPos corner = new BlockPos(worldsAndPlaces.nextInt(20_000) - 10_000, -59,
                worldsAndPlaces.nextInt(20_000) - 10_000);
            boolean found = false;
            for (int x = 0; x < wide && !found; x++) {
                for (int z = 0; z < deep && !found; z++) {
                    found = BoardSlips.roll(BoardSlips.seed(world, 0L, corner.offset(x, 0, z)), types(), LEVELS,
                            BoardLevels.FIRST_LEVEL).stream()
                        .allMatch(slot -> slot.slip().type().equals(rare));
                }
            }
            if (!found) {
                without++;
            }
        }
        assertTrue(without < 2 * expected,
            without + " patches of " + worlds + " never had an all-mushroom day, where about " + Math.round(expected)
                + " would");
    }

    @Test
    void rolledTargetsStayWithinTheTypeAmountAsItsDifficultyScalesIt() {
        for (long day = 0; day < 50; day++) {
            for (BoardSlot slot : BoardSlips.roll(BoardSlips.seed(1L, day, BlockPos.ZERO), types(), LEVELS,
                    BoardLevels.FIRST_LEVEL)) {
                TaskDifficulty difficulty = slot.slip().difficulty();
                assertTrue(slot.slip().target() >= difficulty.scaleAmount(8) && slot.slip().target() <= difficulty.scaleAmount(16),
                    () -> difficulty + " target " + slot.slip().target());
                assertEquals(0, slot.slip().progress());
            }
        }
    }

    @Test
    void noLoadedTypesMeansNoSlips() {
        assertEquals(List.of(), BoardSlips.roll(1L, new TreeMap<>(), LEVELS, BoardLevels.FIRST_LEVEL));
    }

    // ---- levels ----------------------------------------------------------------

    @Test
    void aBoardPutsUpAsManySlipsAsItsLevelSays() {
        long seed = BoardSlips.seed(42L, 7L, new BlockPos(10, 64, -3));

        assertEquals(3, BoardSlips.roll(seed, types(), LEVELS, BoardLevels.FIRST_LEVEL).size());
        assertEquals(4, BoardSlips.roll(seed, types(), LEVELS, 2).size());
        assertEquals(5, BoardSlips.roll(seed, types(), LEVELS, LEVELS.top()).size());
        assertEquals(5, BoardSlips.roll(seed, types(), LEVELS, LEVELS.top() + 4).size(),
            "a board saved at a level the pack no longer has goes by the top one");
    }

    @Test
    void upgradingKeepsTheSlipsTheBoardAlreadyHad() {
        long seed = BoardSlips.seed(42L, 7L, new BlockPos(10, 64, -3));
        List<BoardSlot> before = BoardSlips.roll(seed, types(), LEVELS, BoardLevels.FIRST_LEVEL);
        List<BoardSlot> taken = List.of(before.get(0).claim(TAKER), before.get(1), before.get(2));

        List<BoardSlot> after = BoardSlips.topUp(taken, seed, types(), LEVELS, 2);

        assertEquals(4, after.size());
        assertEquals(taken, after.subList(0, 3));
        assertEquals(after, BoardSlips.topUp(taken, seed, types(), LEVELS, 2));
    }

    @Test
    void aTopUpThatIsNotNeededChangesNothing() {
        long seed = BoardSlips.seed(42L, 7L, BlockPos.ZERO);
        List<BoardSlot> slots = BoardSlips.roll(seed, types(), LEVELS, 2);

        assertSame(slots, BoardSlips.topUp(slots, seed, types(), LEVELS, BoardLevels.FIRST_LEVEL));
    }

    @Test
    void workATooLowBoardCannotPutUpStaysOff() {
        SortedMap<ResourceLocation, PetTaskType> types = types();
        types.put(id("melee_hunting"), new PetTaskType(id("fencer"), PetWorkCounters.SLAY, PetTask.NO_ICON,
            UniformInt.of(3, 6), reward("melee_hunting"), 50, 2, Optional.empty()));

        for (long day = 0; day < 50; day++) {
            long seed = BoardSlips.seed(1L, day, BlockPos.ZERO);
            assertTrue(BoardSlips.roll(seed, types, LEVELS, BoardLevels.FIRST_LEVEL).stream()
                .noneMatch(slot -> slot.slip().counter().equals(PetWorkCounters.SLAY)));
        }
        assertTrue(LongStream.range(0, 50)
            .anyMatch(day -> BoardSlips.roll(BoardSlips.seed(1L, day, BlockPos.ZERO), types, LEVELS, 2).stream()
                .anyMatch(slot -> slot.slip().counter().equals(PetWorkCounters.SLAY))));
    }

    // ---- difficulty ------------------------------------------------------------

    @Test
    void harderDifficultiesWaitForTheirLevel() {
        Set<TaskDifficulty> seen = EnumSet.noneOf(TaskDifficulty.class);
        for (long day = 0; day < 200; day++) {
            long seed = BoardSlips.seed(3L, day, BlockPos.ZERO);
            for (BoardSlot slot : BoardSlips.roll(seed, types(), MANY_LEVELS, 2)) {
                assertTrue(slot.slip().difficulty().minLevel() <= 2, () -> "a level 2 board put up " + slot.slip().difficulty());
            }
            BoardSlips.roll(seed, types(), MANY_LEVELS, 6).forEach(slot -> seen.add(slot.slip().difficulty()));
        }
        assertEquals(EnumSet.allOf(TaskDifficulty.class), seen, "a level 6 board puts every difficulty up in time");
    }

    @Test
    void aSlipPaysFromTheTableOfItsDifficulty() {
        for (BoardSlot slot : BoardSlips.roll(BoardSlips.seed(9L, 4L, BlockPos.ZERO), types(), MANY_LEVELS, 6)) {
            PetTask slip = slot.slip();
            assertEquals(slip.difficulty().rewardTable(reward(slip.type().getPath())), slip.reward());
        }
        assertEquals(reward("weeding"), TaskDifficulty.NORMAL.rewardTable(reward("weeding")));
        assertEquals(reward("weeding_hard"), TaskDifficulty.HARD.rewardTable(reward("weeding")));
    }

    @Test
    void harderMeansMoreWorkAndMorePay() {
        TaskDifficulty[] all = TaskDifficulty.values();
        for (int i = 1; i < all.length; i++) {
            assertTrue(all[i].scaleAmount(10) > all[i - 1].scaleAmount(10), all[i] + " asks no more than " + all[i - 1]);
            assertTrue(all[i].scalePay(4) > all[i - 1].scalePay(4), all[i] + " pays no more than " + all[i - 1]);
        }
        assertEquals(10, TaskDifficulty.NORMAL.scaleAmount(10));
        assertEquals(1, TaskDifficulty.EASY.scaleAmount(1), "never less than one");
        assertEquals(TaskDifficulty.NORMAL, TaskDifficulty.byId("no-such-difficulty"), "an unknown one reads as the default");
    }

    // ---- the job a board is set to ---------------------------------------------

    @Test
    void aBoardSetToOneJobPutsUpOnlyThatJobsSlips() {
        for (long day = 0; day < 30; day++) {
            long seed = BoardSlips.seed(5L, day, BlockPos.ZERO);
            for (ResourceLocation job : List.of(FARMER, MUSICIAN, FENCER)) {
                assertTrue(BoardSlips.roll(seed, jobTypes(), MANY_LEVELS, 2, Optional.of(job)).stream()
                    .allMatch(slot -> slot.slip().capability().equals(job)));
            }
        }
    }

    @Test
    void aBoardSetToAJobItHasNoWorkForYetPutsUpEveryJobs() {
        // Fencing waits for level 2; a level 1 board set to it does not hang nothing.
        List<BoardSlot> slots = BoardSlips.roll(BoardSlips.seed(5L, 1L, BlockPos.ZERO), jobTypes(), MANY_LEVELS,
            BoardLevels.FIRST_LEVEL, Optional.of(FENCER));
        assertEquals(MANY_LEVELS.slipsAt(BoardLevels.FIRST_LEVEL), slots.size());
        assertTrue(slots.stream().noneMatch(slot -> slot.slip().capability().equals(FENCER)));
    }

    @Test
    void aBoardWithNoFilterGivesEveryJobAShareBeforeAnyGetsASecond() {
        for (long day = 0; day < 100; day++) {
            long seed = BoardSlips.seed(8L, day, new BlockPos(3, 64, 3));
            List<BoardSlot> slots = BoardSlips.roll(seed, jobTypes(), MANY_LEVELS, 2);
            Map<ResourceLocation, Long> byJob = slots.stream()
                .collect(Collectors.groupingBy(slot -> slot.slip().capability(), Collectors.counting()));
            assertEquals(3, byJob.size(), "a level 2 board with three jobs to put up lets one go without");
            long most = byJob.values().stream().mapToLong(Long::longValue).max().orElseThrow();
            long least = byJob.values().stream().mapToLong(Long::longValue).min().orElseThrow();
            assertTrue(most - least <= 1, () -> "jobs are not shared evenly: " + byJob);
        }
    }

    @Test
    void whichJobsAreOfferedDependsOnTheBoardsLevel() {
        assertEquals(List.of(FARMER, MUSICIAN), BoardSlips.jobsAt(jobTypes(), MANY_LEVELS, BoardLevels.FIRST_LEVEL));
        assertEquals(List.of(FARMER, FENCER, MUSICIAN), BoardSlips.jobsAt(jobTypes(), MANY_LEVELS, 2));
    }

    @Test
    void changingTheJobRollsAgainOnlyTheSlipsNobodyHasAHandOn() {
        long seed = BoardSlips.seed(42L, 7L, new BlockPos(10, 64, -3));
        List<BoardSlot> before = BoardSlips.roll(seed, jobTypes(), MANY_LEVELS, 2);
        List<BoardSlot> held = List.of(before.get(0).claim(TAKER), before.get(1).reserve(OTHER, NOW + 100),
            before.get(2), before.get(3));

        List<BoardSlot> after = BoardSlips.refill(held, seed, jobTypes(), MANY_LEVELS, 2, Optional.of(MUSICIAN), NOW);

        assertEquals(held.size(), after.size());
        assertEquals(held.get(0), after.get(0), "a taken slip is left alone");
        assertEquals(held.get(1), after.get(1), "a slip a pet is on its way to is left alone");
        assertEquals(MUSICIAN, after.get(2).slip().capability());
        assertEquals(MUSICIAN, after.get(3).slip().capability());
        assertTrue(after.get(2).openTo(PET, NOW));
    }

    @Test
    void aReservationThatHasLapsedIsNotHeldAnyMore() {
        long seed = BoardSlips.seed(42L, 7L, BlockPos.ZERO);
        List<BoardSlot> before = BoardSlips.roll(seed, jobTypes(), MANY_LEVELS, 2);
        List<BoardSlot> lapsed = List.of(before.get(0).reserve(OTHER, NOW - 1), before.get(1), before.get(2), before.get(3));

        List<BoardSlot> after = BoardSlips.refill(lapsed, seed, jobTypes(), MANY_LEVELS, 2, Optional.of(FARMER), NOW);

        assertTrue(after.stream().allMatch(slot -> slot.slip().capability().equals(FARMER)));
    }

    @Test
    void settingTheJobBackGivesBackTheSlipsTheBoardHad() {
        long seed = BoardSlips.seed(42L, 7L, new BlockPos(10, 64, -3));
        List<BoardSlot> random = BoardSlips.roll(seed, jobTypes(), MANY_LEVELS, 2);
        List<BoardSlot> one = BoardSlips.refill(random, seed, jobTypes(), MANY_LEVELS, 2, Optional.of(FARMER), NOW);

        assertEquals(random, BoardSlips.refill(one, seed, jobTypes(), MANY_LEVELS, 2, Optional.empty(), NOW),
            "toggling the filter is not a way to roll for better slips");
    }

    // ---- finding ---------------------------------------------------------------

    @Test
    void findsTheFirstOpenSlipForThePetsCapability() {
        List<BoardSlot> slots = List.of(slot(MUSICIAN), slot(FARMER), slot(FARMER));

        assertEquals(OptionalInt.of(1), BoardSlips.find(slots, FARMER, PET, false, NOON, NOW, ANY_SLIP));
        assertEquals(OptionalInt.of(0), BoardSlips.find(slots, MUSICIAN, PET, false, NOON, NOW, ANY_SLIP));
        assertEquals(OptionalInt.empty(), BoardSlips.find(slots, id("fencer"), PET, false, NOON, NOW, ANY_SLIP));
    }

    @Test
    void skipsTakenSlipsAndSlipsHeldByAnotherPet() {
        List<BoardSlot> slots = List.of(taken(FARMER), slot(FARMER).reserve(OTHER, NOW + 10), slot(FARMER));

        assertEquals(OptionalInt.of(2), BoardSlips.find(slots, FARMER, PET, false, NOON, NOW, ANY_SLIP));
    }

    @Test
    void aLapsedReservationFreesTheSlip() {
        List<BoardSlot> slots = List.of(slot(FARMER).reserve(OTHER, NOW));

        assertEquals(OptionalInt.of(0), BoardSlips.find(slots, FARMER, PET, false, NOON, NOW, ANY_SLIP));
        assertFalse(slots.get(0).reservedBy(OTHER, NOW));
    }

    @Test
    void aPetFindsTheSlipItHoldsFirst() {
        List<BoardSlot> slots = List.of(slot(FARMER), slot(FARMER).reserve(PET, NOW + 10));

        assertEquals(OptionalInt.of(1), BoardSlips.find(slots, FARMER, PET, false, NOON, NOW, ANY_SLIP));
    }

    /** A slip the pet may not take, such as one asking a licence it lacks, is left for another. */
    @Test
    void aSlipThePetMayNotTakeIsLeftForAnother() {
        List<BoardSlot> slots = List.of(slot(FARMER), slot(FARMER));
        PetTask first = slots.get(0).slip();

        assertEquals(OptionalInt.of(1), BoardSlips.find(slots, FARMER, PET, false, NOON, NOW, slip -> slip != first));
    }

    /** A hold the pet can no longer use, such as a slip for music after its song is gone, is not found to be claimed. */
    @Test
    void aSlipTheHeldPetMayNoLongerTakeIsNotFound() {
        List<BoardSlot> slots = List.of(slot(FARMER).reserve(PET, NOW + 10));

        assertEquals(OptionalInt.empty(), BoardSlips.find(slots, FARMER, PET, false, NOON, NOW, slip -> false));
    }

    @Test
    void wildPetsOnlyTakeWhatIsLeftLaterInTheDay() {
        List<BoardSlot> slots = List.of(slot(FARMER));

        assertEquals(OptionalInt.empty(), BoardSlips.find(slots, FARMER, PET, true, BoardSlips.WILD_CLAIM_DELAY - 1, NOW, ANY_SLIP));
        assertEquals(OptionalInt.of(0), BoardSlips.find(slots, FARMER, PET, true, BoardSlips.WILD_CLAIM_DELAY, NOW, ANY_SLIP));
        assertEquals(OptionalInt.of(0), BoardSlips.find(slots, FARMER, PET, false, 0L, NOW, ANY_SLIP));
    }

    @Test
    void aWildPetKeepsTheSlipItAlreadyHolds() {
        List<BoardSlot> slots = List.of(slot(FARMER).reserve(PET, NOW + 10));

        assertEquals(OptionalInt.of(0), BoardSlips.find(slots, FARMER, PET, true, 0L, NOW, ANY_SLIP));
    }

    @Test
    void claimingAndReleasingClearTheReservation() {
        BoardSlot held = slot(FARMER).reserve(PET, NOW + 10);

        assertTrue(held.reservedBy(PET, NOW));
        assertTrue(held.release().openTo(OTHER, NOW));
        assertTrue(held.claim(TAKER).claimed());
        assertFalse(held.claim(TAKER).openTo(PET, NOW));
        assertEquals("Usagi (Dwinovo)", TAKER.describe());
        assertEquals("Usagi", new BoardSlot.Claim("Usagi", "").describe());
    }

    // ---- helpers ---------------------------------------------------------------

    @Test
    void theSlipsStillHangingAreTheOnesNobodyTookDown() {
        List<BoardSlot> slots = List.of(slot(FARMER), taken(FARMER), slot(MUSICIAN).reserve(OTHER, NOW + 100));

        assertEquals(0b101, BoardSlips.hanging(slots), "a taken slip still hangs, or a held one came down early");
        assertEquals(0, BoardSlips.hanging(List.of()), "an empty board hangs something");
    }

    private static SortedMap<ResourceLocation, PetTaskType> types() {
        SortedMap<ResourceLocation, PetTaskType> types = new TreeMap<>();
        types.put(id("weeding"), new PetTaskType(FARMER, WorkData.WEED_PULLED, PetTask.NO_ICON,
            UniformInt.of(8, 16), reward("weeding"), 3, BoardLevels.FIRST_LEVEL, Optional.empty()));
        types.put(id("mushroom_picking"), new PetTaskType(FARMER, WorkData.MUSHROOM_PICKED, PetTask.NO_ICON,
            UniformInt.of(8, 16), reward("mushroom_picking"), 2, BoardLevels.FIRST_LEVEL, Optional.empty()));
        return types;
    }

    /** Farming and music from the first level, fencing from the second. */
    private static SortedMap<ResourceLocation, PetTaskType> jobTypes() {
        SortedMap<ResourceLocation, PetTaskType> types = types();
        types.put(id("street_performance"), new PetTaskType(MUSICIAN, WorkData.PLAY_MUSIC_SECOND, PetTask.NO_ICON,
            UniformInt.of(120, 240), reward("street_performance"), 1, BoardLevels.FIRST_LEVEL, Optional.empty()));
        types.put(id("melee_hunting"), new PetTaskType(FENCER, PetWorkCounters.SLAY, PetTask.NO_ICON,
            UniformInt.of(3, 6), reward("melee_hunting"), 2, 2, Optional.empty()));
        return types;
    }

    private static BoardSlot taken(ResourceLocation capability) {
        return slot(capability).claim(TAKER);
    }

    private static BoardSlot slot(ResourceLocation capability) {
        return BoardSlot.open(new PetTask(id("test"), capability, WorkData.WEED_PULLED, PetTask.NO_ICON, 10,
            reward("test"), 0));
    }

    private static ResourceLocation reward(String path) {
        return id("pet_task/" + path);
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation("chiikawa", path);
    }
}
