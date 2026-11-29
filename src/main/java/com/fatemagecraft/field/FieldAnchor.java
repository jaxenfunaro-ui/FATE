package com.fatemagecraft.field;

/**
 * The canon ways to anchor a Bounded Field (TYPE-MOON wiki, "Bounded Field", "Runes", "Jewel Magecraft"),
 * each with its tradition's strengths.
 *
 * @param capacity  prana it holds
 * @param radius    reach (plus {@link #WORKSHOP_BONUS} inside its owner's Workshop)
 * @param income    ambient-Mana income multiplier
 * @param upkeep    mode-upkeep multiplier
 * @param gemPour   Od multiplier when a charged gem is poured in
 * @param ritual    inert until its owner completes the {@value #RITUAL_SECONDS} s ritual standing in it
 */
public enum FieldAnchor {
    /** Rune Magecraft: engraved once, then released as a Single-Action (Tiwaz, the rune of protection). */
    RUNESTONE(200f, 10, 1f, 1f, 1f, false),
    /** Jewel Magecraft: jewels are excellent vessels that accumulate magical energy, but draw none from the land. */
    JEWEL_BARRIER(1200f, 12, 0f, 1f, 1.5f, false),
    /** A magic circle drawn on the ground: "encircling a prepared component", worked into the land by ritual. */
    RITUAL_CIRCLE(400f, 16, 2f, 0.75f, 1f, true);

    public static final int WORKSHOP_BONUS = 8;
    public static final int RITUAL_SECONDS = 10;

    public final float capacity, income, upkeep, gemPour;
    public final int radius;
    public final boolean ritual;

    FieldAnchor(float capacity, int radius, float income, float upkeep, float gemPour, boolean ritual) {
        this.capacity = capacity;
        this.radius = radius;
        this.income = income;
        this.upkeep = upkeep;
        this.gemPour = gemPour;
        this.ritual = ritual;
    }
}
