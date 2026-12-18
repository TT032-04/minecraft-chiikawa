package com.dwinovo.chiikawa.entity;

/**
 * How hungry a pet is, by where its bar stands: the bands the pet's hunger is told by. Only {@link #HUNGRY} and
 * {@link #STARVING} are hungry, which is {@link AbstractPet#HUNGRY_AT} and below; the others are for telling how well fed
 * the pet is. Starving is a pet with nothing left in the bar, which suffers nothing for it, but cannot mend either.
 */
public enum HungerLevel {
    /** Sixteen to twenty: well fed. */
    FULL(16),
    /** Eleven to fifteen. */
    NORMAL(11),
    /** Seven to ten: not hungry, but not far from it. */
    CAUTION(7),
    /** One to six: hungry, so that it eats before anything else. */
    HUNGRY(1),
    /** Nothing in the bar. */
    STARVING(0);

    private final int lowest;

    HungerLevel(int lowest) {
        this.lowest = lowest;
    }

    /** @return the band a bar of this many points is in; a bar below nothing is starving, one above full is full */
    public static HungerLevel of(int food) {
        for (HungerLevel level : values()) {
            if (food >= level.lowest) {
                return level;
            }
        }
        return STARVING;
    }
}
