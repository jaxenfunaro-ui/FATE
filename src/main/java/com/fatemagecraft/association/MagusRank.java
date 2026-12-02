package com.fatemagecraft.association;

/**
 * A magus's Rank in the Clock Tower (TYPE-MOON wiki, "Clock Tower magus rankings"), lowest first.
 * The Clock Tower does "not consider self-taught magi or unassociated with the Clock Tower to be
 * magi", so everyone starts as an {@link #OUTSIDER}; Frame is the first rank, for those recognized
 * as "a legitimate magus". Fes, the honorary rank, is held apart from this ladder.
 */
public enum MagusRank {
    OUTSIDER, FRAME, COUNT, CAUSE, PRIDE, BRAND, GRAND;

    public String translationKey() {
        return "rank.fatemagecraft." + name().toLowerCase(java.util.Locale.ROOT);
    }

    public static MagusRank of(int ordinal) {
        return values()[Math.clamp(ordinal, 0, values().length - 1)];
    }
}
