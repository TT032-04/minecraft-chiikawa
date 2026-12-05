package com.dwinovo.chiikawa.entity.anim;

/** Job role as seen by the animation layer. */
public enum PetJobRole {
    NONE,
    FARMER,
    FENCER,
    ARCHER,
    MUSICIAN,
    LANCER,
    LUMBERJACK,
    FISHER;

    public static PetJobRole fromId(int jobId) {
        return switch (jobId) {
            case 1 -> FARMER;
            case 2 -> FENCER;
            case 3 -> ARCHER;
            case 4 -> MUSICIAN;
            case 5 -> LANCER;
            case 6 -> LUMBERJACK;
            case 8 -> FISHER;
            default -> NONE;
        };
    }
}
