package com.dwinovo.chiikawa.task;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SortedMap;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.RandomSupport;

/**
 * The rules of a labor board's daily slips, kept free of the block entity so they can be
 * tested on their own.
 */
public final class BoardSlips {
    /** Gives every slip a roll of its own, so a board that grows keeps the slips it had. */
    private static final long SLIP_SEED_STEP = 0x632BE59BD9B4E019L;
    /** Stirs the order the jobs take their turns in apart from the rolls of the slips themselves. */
    private static final long JOB_ORDER_SALT = 0x5DEECE66DL;
    /** Wild pets only take what owned pets left: from this long after sunrise on. */
    public static final long WILD_CLAIM_DELAY = 12000L;
    /** How long a pet on its way holds a slip before it lapses. */
    public static final int RESERVATION_TICKS = 1200;

    private BoardSlips() {
    }

    /**
     * The same board on the same day rolls the same slips, whoever looks at it first.
     *
     * @param worldSeed the world seed
     * @param day the day number, counted in whole days of time of day
     * @param pos the board's position
     * @return the seed of that board's roll for that day
     */
    public static long seed(long worldSeed, long day, BlockPos pos) {
        return worldSeed ^ (day * 0x9E3779B97F4A7C15L) ^ (pos.asLong() * 0xC2B2AE3D27D4EB4FL);
    }

    /**
     * @param seed see {@link #seed}
     * @param types the loaded task types in id order
     * @param levels what each level of board puts up
     * @param level the board's level, which decides how many slips and which kinds
     * @return the day's slips, none when no types are loaded
     */
    public static List<BoardSlot> roll(long seed, SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels,
            int level) {
        return roll(seed, types, levels, level, Optional.empty());
    }

    /**
     * @param job the one job the board is set to put slips up for, or empty for every job in turn
     * @see #roll(long, SortedMap, BoardLevels, int)
     */
    public static List<BoardSlot> roll(long seed, SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels,
            int level, Optional<ResourceLocation> job) {
        return topUp(List.of(), seed, types, levels, level, job);
    }

    /**
     * Puts up whatever slips a board of this level is short of, leaving the ones already
     * on it alone: an upgrade paid for at noon adds a slip rather than sweeping away the
     * ones pets are out working on. Each slip rolls from its own seed, so the slips a
     * board has had all day stay exactly what they were.
     *
     * @param slots what is on the board already
     * @return the board's slips, the old ones first
     */
    public static List<BoardSlot> topUp(List<BoardSlot> slots, long seed,
            SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels, int level) {
        return topUp(slots, seed, types, levels, level, Optional.empty());
    }

    /**
     * @param job the one job the board is set to put slips up for, or empty for every job in turn
     * @see #topUp(List, long, SortedMap, BoardLevels, int)
     */
    public static List<BoardSlot> topUp(List<BoardSlot> slots, long seed,
            SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels, int level,
            Optional<ResourceLocation> job) {
        int wanted = levels.slipsAt(level);
        if (slots.size() >= wanted) {
            return slots;
        }
        return fill(new ArrayList<>(slots), wanted, seed, types, levels, level, job).orElse(slots);
    }

    /**
     * Puts the slips nobody has a hand on up again, for a board that was set to another job: a
     * slip a pet has taken or is walking over to take stays exactly as it is, and every other
     * is rolled anew for the job the board is now set to. Rolled from the same seeds as the
     * day's first slips, so setting a board back gives back the slips it had.
     *
     * @param slots what is on the board
     * @param gameTime the current game time, for reservations
     * @return the board's slips with the open ones rolled again, or {@code slots} itself if there is nothing to roll from
     */
    public static List<BoardSlot> refill(List<BoardSlot> slots, long seed,
            SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels, int level,
            Optional<ResourceLocation> job, long gameTime) {
        List<BoardSlot> kept = new ArrayList<>(slots.size());
        for (BoardSlot slot : slots) {
            boolean held = slot.claimed() || slot.reservation().filter(reserved -> reserved.until() > gameTime).isPresent();
            kept.add(held ? slot : null);
        }
        return fill(kept, Math.max(slots.size(), levels.slipsAt(level)), seed, types, levels, level, job).orElse(slots);
    }

    /**
     * The jobs a board of this level has slips to put up for: what its filter can be set to.
     *
     * @return their capability ids in id order
     */
    public static List<ResourceLocation> jobsAt(SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels,
            int level) {
        return offered(types, levels, level, Optional.empty()).stream()
            .map(entry -> entry.getValue().capability())
            .distinct()
            .sorted()
            .toList();
    }

    /**
     * Fills the empty places ({@code null}) and the places past the end of {@code slots}, up to
     * {@code wanted} of them, and keeps the rest.
     *
     * @return the board's slips, or empty when there are no types to roll from
     */
    private static Optional<List<BoardSlot>> fill(List<BoardSlot> slots, int wanted, long seed,
            SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels, int level,
            Optional<ResourceLocation> job) {
        List<Map.Entry<ResourceLocation, PetTaskType>> offered = offered(types, levels, level, job);
        if (offered.stream().mapToInt(entry -> entry.getValue().weight()).sum() == 0) {
            return Optional.empty();
        }
        // Every job in turn, rather than whichever the dice favour: a board is never all one job's work while another job
        // has none, and a job a board has just come to offer is put up at once. The jobs are in a day's order of their own.
        List<ResourceLocation> jobs = new ArrayList<>(offered.stream()
            .map(entry -> entry.getValue().capability())
            .distinct()
            .sorted()
            .toList());
        Collections.shuffle(jobs, new java.util.Random(RandomSupport.mixStafford13(seed ^ JOB_ORDER_SALT)));
        Map<ResourceLocation, Integer> up = new HashMap<>();
        for (BoardSlot slot : slots) {
            if (slot != null) {
                up.merge(slot.slip().capability(), 1, Integer::sum);
            }
        }
        int boardLevel = levels.clamp(level);
        while (slots.size() < wanted) {
            slots.add(null);
        }
        for (int i = 0; i < wanted; i++) {
            if (slots.get(i) != null) {
                continue;
            }
            ResourceLocation next = jobs.get(0);
            for (ResourceLocation candidate : jobs) {
                if (up.getOrDefault(candidate, 0) < up.getOrDefault(next, 0)) {
                    next = candidate;
                }
            }
            up.merge(next, 1, Integer::sum);
            ResourceLocation chosen = next;
            List<Map.Entry<ResourceLocation, PetTaskType>> ofJob = offered.stream()
                .filter(entry -> entry.getValue().capability().equals(chosen))
                .toList();
            slots.set(i, rollOne(seed, i, ofJob, boardLevel));
        }
        return Optional.of(List.copyOf(slots));
    }

    /**
     * The types a board of this level puts up, for the one job it is set to, if that job has any
     * to put up: a board set to a job it has no work for yet goes by every job rather than hang
     * nothing.
     */
    private static List<Map.Entry<ResourceLocation, PetTaskType>> offered(
            SortedMap<ResourceLocation, PetTaskType> types, BoardLevels levels, int level,
            Optional<ResourceLocation> job) {
        List<Map.Entry<ResourceLocation, PetTaskType>> offered = types.entrySet().stream()
            .filter(entry -> entry.getValue().minLevel() <= levels.clamp(level))
            .toList();
        List<Map.Entry<ResourceLocation, PetTaskType>> forJob = job
            .map(wanted -> offered.stream().filter(entry -> entry.getValue().capability().equals(wanted)).toList())
            .orElse(offered);
        return forJob.isEmpty() ? offered : forJob;
    }

    /**
     * Which of a board's slips still hang on it, a bit for each place from the lowest up:
     * every one nobody has taken down. A slip a pet is on its way to is still there to see
     * until the pet gets there.
     */
    public static int hanging(List<BoardSlot> slots) {
        int hanging = 0;
        for (int i = 0; i < slots.size(); i++) {
            if (!slots.get(i).claimed()) {
                hanging |= 1 << i;
            }
        }
        return hanging;
    }

    /**
     * The slip at one place on the board: the same one every time it is worked out. The
     * seed is stirred before it is used, as the game stirs a seed it makes from a position:
     * the game's random numbers start out alike from seeds that are alike, and a board's
     * seed and its neighbour's are alike, so unstirred, boards side by side put up much the
     * same slips.
     *
     * @param ofJob the types of the one job this slip is for
     */
    private static BoardSlot rollOne(long seed, int index,
            List<Map.Entry<ResourceLocation, PetTaskType>> ofJob, int boardLevel) {
        RandomSource random = RandomSource.create(RandomSupport.mixStafford13(seed + index * SLIP_SEED_STEP));
        int totalWeight = ofJob.stream().mapToInt(entry -> entry.getValue().weight()).sum();
        int pick = random.nextInt(totalWeight);
        Map.Entry<ResourceLocation, PetTaskType> chosen = ofJob.get(ofJob.size() - 1);
        for (Map.Entry<ResourceLocation, PetTaskType> entry : ofJob) {
            pick -= entry.getValue().weight();
            if (pick < 0) {
                chosen = entry;
                break;
            }
        }
        return BoardSlot.open(chosen.getValue().roll(chosen.getKey(), random, difficulty(random, boardLevel)));
    }

    /** How hard a slip rolled on a board of this level is, by the weights of the difficulties it has reached. */
    private static TaskDifficulty difficulty(RandomSource random, int boardLevel) {
        int total = 0;
        for (TaskDifficulty difficulty : TaskDifficulty.values()) {
            total += difficulty.weightAt(boardLevel);
        }
        int pick = random.nextInt(total);
        for (TaskDifficulty difficulty : TaskDifficulty.values()) {
            pick -= difficulty.weightAt(boardLevel);
            if (pick < 0) {
                return difficulty;
            }
        }
        return TaskDifficulty.DEFAULT;
    }

    /**
     * The slip a pet would take: the one it already holds, otherwise the first open one
     * for its capability that it may take. Wild pets only look once {@link #WILD_CLAIM_DELAY}
     * has passed.
     *
     * @param slots the board's slips
     * @param capability the pet's capability id
     * @param pet the pet's UUID
     * @param wild whether the pet has no owner
     * @param timeOfDay ticks since sunrise
     * @param gameTime the current game time, for reservations
     * @param mayTake whether the pet may take a slip at all, such as one that asks a licence of it or work it cannot do now;
     *        asked of a slip it holds too, so a hold it can no longer use is not claimed
     * @return the slip's index
     */
    public static OptionalInt find(List<BoardSlot> slots, ResourceLocation capability, UUID pet, boolean wild,
            long timeOfDay, long gameTime, Predicate<PetTask> mayTake) {
        for (int i = 0; i < slots.size(); i++) {
            BoardSlot slot = slots.get(i);
            if (slot.reservedBy(pet, gameTime) && slot.slip().capability().equals(capability) && mayTake.test(slot.slip())) {
                return OptionalInt.of(i);
            }
        }
        if (wild && timeOfDay < WILD_CLAIM_DELAY) {
            return OptionalInt.empty();
        }
        for (int i = 0; i < slots.size(); i++) {
            BoardSlot slot = slots.get(i);
            if (slot.slip().capability().equals(capability) && slot.openTo(pet, gameTime) && mayTake.test(slot.slip())) {
                return OptionalInt.of(i);
            }
        }
        return OptionalInt.empty();
    }
}
