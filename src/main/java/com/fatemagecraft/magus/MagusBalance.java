package com.fatemagecraft.magus;

/**
 * Tuning constants for Phase 1. Kept in one place so the numbers can later move into a config
 * without touching logic. Units: "prana" for energy, ticks for time.
 */
public final class MagusBalance {
    private MagusBalance() {}

    // --- Magic Circuits ---
    public static final int MIN_CIRCUITS = 1;
    public static final int MAX_CIRCUITS = 100;
    public static final float MIN_QUALITY = 0.5f;
    public static final float MAX_QUALITY = 3.0f;

    /** Max prana a single action may push through the circuits, per circuit. */
    public static final float OUTPUT_PER_CIRCUIT = 2.0f;

    // --- Od (internal) ---
    public static final float OD_BASE = 50.0f;
    public static final float OD_PER_CIRCUIT = 5.0f;
    /** Ticks for a full Od refill with circuits closed / open. */
    public static final float OD_REFILL_TICKS_IDLE = 4800f;   // 4 min
    public static final float OD_REFILL_TICKS_ACTIVE = 12000f; // 10 min — the body is busy converting
    /** Od is life-force: regenerating it costs the body food. */
    public static final float OD_REGEN_FOOD_EXHAUSTION = 0.004f;
    public static final float EXHAUSTION_THRESHOLD = 0.15f;
    public static final float SEVERE_EXHAUSTION_THRESHOLD = 0.05f;

    // --- Mana (Greater Source) ---
    /** Mana a fully-open circuit system can hold, per circuit. */
    public static final float MANA_CAPACITY_PER_CIRCUIT = 1.5f;
    /** Mana drawn per tick per circuit at density 1.0 and quality 1.0. */
    public static final float MANA_DRAW_PER_CIRCUIT_TICK = 0.004f;
    /** Ambient Mana held in circuits leaks back into the world once they close. */
    public static final float MANA_LEAK_PER_TICK = 0.5f;

    // --- Elements ---
    /** Cost multiplier when a craft matches one of the caster's elements (30% reduction). */
    public static final float ELEMENT_MATCH_COST = 0.70f;

    // --- Circuit heat ---
    public static final float HEAT_OVERHEAT = 100f;
    public static final float HEAT_BACKLASH = 160f;
    public static final float HEAT_MAX = 200f;
    /** Heat per tick just from keeping circuits open (~4 minutes at quality 1.0 to overheat). */
    public static final float HEAT_SUSTAIN_PER_TICK = 0.02f;
    public static final float HEAT_DECAY_PER_TICK = 0.35f;
    /** Heat added per 100% of output cap exceeded by a single action. */
    public static final float HEAT_PER_OVERDRAW = 45f;
}
