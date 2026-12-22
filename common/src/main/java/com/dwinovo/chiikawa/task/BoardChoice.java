package com.dwinovo.chiikawa.task;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * Which labor board a pet remembers, out of those it can see. A board set aside for the pet comes before a board open to all,
 * and a board set aside for other pets is none it looks at. Within either, the one with a slip the pet would take comes
 * first, so that the nearest board having nothing for it does not hide a farther one that has; and then the nearest.
 */
public final class BoardChoice {
    /** A board that names this pet. */
    public static final int DESIGNATED = 0;
    /** A board that names no pet. */
    public static final int OPEN = 1;
    /** A board that names other pets only. */
    public static final int EXCLUDED = -1;

    private BoardChoice() {
    }

    /**
     * @param pos where the board is
     * @param tier {@link #DESIGNATED}, {@link #OPEN} or {@link #EXCLUDED}
     * @param offers whether the board has a slip the pet would take now
     * @param distanceSqr how far it is from the pet, squared
     */
    public record Candidate(BlockPos pos, int tier, boolean offers, double distanceSqr) {
    }

    /** @return the board the pet goes by, if it has any it may use */
    public static Optional<Candidate> best(Collection<Candidate> boards) {
        return boards.stream()
            .filter(board -> board.tier() != EXCLUDED)
            .min(Comparator.comparingInt(Candidate::tier)
                .thenComparingInt(board -> board.offers() ? 0 : 1)
                .thenComparingDouble(Candidate::distanceSqr)
                .thenComparingLong(board -> board.pos().asLong()));
    }
}
