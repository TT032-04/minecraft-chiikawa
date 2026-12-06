package com.dwinovo.chiikawa.task;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import net.minecraft.resources.ResourceLocation;

/**
 * How hard a slip on a labor board is, named on the slip and priced by it: the harder a
 * slip, the more work it asks of a pet and the better it pays, and the dearer a board has
 * to be before it puts the harder ones up at all.
 *
 * <p>Rolled onto a slip with its amount and kept on it, so a slip a pet carries stays what it
 * was whatever a later version of this table says.
 */
public enum TaskDifficulty {
    /** Little work for little pay. */
    EASY("easy", BoardLevels.FIRST_LEVEL, 0.6, 0.6, 0.2F),
    /** What every slip was before slips had a difficulty. */
    NORMAL("normal", BoardLevels.FIRST_LEVEL, 1.0, 1.0, 0.3F),
    /** Half as much work again, for rather more than half as much pay again. */
    HARD("hard", 3, 1.5, 1.8, 0.4F),
    /** Twice the work, for nearly three times the pay. */
    EXPERT("expert", 5, 2.0, 2.8, 0.5F);

    /** What a slip without a difficulty on it, such as one saved by an older version, is. */
    public static final TaskDifficulty DEFAULT = NORMAL;

    /** Written as its {@link #id}; one this version does not know reads as {@link #DEFAULT}. */
    public static final Codec<TaskDifficulty> CODEC = Codec.STRING.xmap(TaskDifficulty::byId, TaskDifficulty::id);

    /** From this board level on, easy slips are rarer, as a board that far up has little use for them. */
    private static final int SEASONED_LEVEL = 5;

    private final String id;
    private final int minLevel;
    private final double amountScale;
    private final double payScale;
    private final float extraChance;

    TaskDifficulty(String id, int minLevel, double amountScale, double payScale, float extraChance) {
        this.id = id;
        this.minLevel = minLevel;
        this.amountScale = amountScale;
        this.payScale = payScale;
        this.extraChance = extraChance;
    }

    /** @return the short lowercase name, which is also what its translation key ends in */
    public String id() {
        return id;
    }

    /** @return the board level a board needs before it puts slips of this difficulty up */
    public int minLevel() {
        return minLevel;
    }

    /** @return the chance a slip of this difficulty pays a little something besides money */
    public float extraChance() {
        return extraChance;
    }

    /**
     * How often a board of this level puts this difficulty up, against the others.
     *
     * @return 0 while the board is below {@link #minLevel()}
     */
    public int weightAt(int boardLevel) {
        if (boardLevel < minLevel) {
            return 0;
        }
        return switch (this) {
            case EASY -> boardLevel >= SEASONED_LEVEL ? 1 : 3;
            case NORMAL -> 4;
            case HARD -> 3;
            case EXPERT -> 2;
        };
    }

    /** @return what a slip asks for in this difficulty, never less than one */
    public int scaleAmount(int amount) {
        return Math.max(1, (int) Math.round(amount * amountScale));
    }

    /** @return a count of pay, or of the extra that comes with it, scaled by this difficulty, never less than one */
    public int scalePay(int count) {
        return Math.max(1, (int) Math.round(count * payScale));
    }

    /**
     * @param base the loot table of the slip type as it pays at {@link #DEFAULT}
     * @return the loot table this difficulty of that type pays from: the base itself for the
     *         default, {@code <base>_<id>} for the others
     */
    public ResourceLocation rewardTable(ResourceLocation base) {
        return this == DEFAULT ? base : new ResourceLocation(base.getNamespace(), base.getPath() + "_" + id);
    }

    /** @return the difficulty with this id, or {@link #DEFAULT} for one that is not known */
    public static TaskDifficulty byId(String id) {
        return Arrays.stream(values()).filter(difficulty -> difficulty.id.equals(id)).findFirst().orElse(DEFAULT);
    }

    /** @return the difficulty at this place in {@link #values()}, as sent to players; {@link #DEFAULT} past the end */
    public static TaskDifficulty byOrdinal(int ordinal) {
        TaskDifficulty[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : DEFAULT;
    }
}
