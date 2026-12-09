package com.fatemagecraft.familiar;

/**
 * The canon familiars (使い魔) a magus can make. TYPE-MOON wiki, Familiar: familiars are "special
 * assistants used by magi... seen as an extension of the magus"; their "magical energy cannot be
 * produced independently and must be supplied by the magus through their spiritual connection"
 * (the {@link #upkeep} each second, drawn from the master's Od).
 *
 * <ul>
 *   <li>{@link #AMETHYST_OWL}: "Amethyst: Rin Tohsaka creates owl Familiars out of it for
 *       reconnaissance purposes" (Jewel Magecraft).</li>
 *   <li>{@link #JADE_BIRD}: "Jade: Used to create bird Familiars by both Tokiomi Tohsaka and Rin
 *       Tohsaka" (Jewel Magecraft).</li>
 *   <li>{@link #STORCH_RITTER} and {@link #ZAHRE}: Illya's Engel Lied, familiars made from her hair:
 *       "Storch Ritter: Stork Knight", and "the Ibis that shoots bullets is Zähre... she can also
 *       transform them into a Degen". "They are autonomous beings that defend her and pursue targets
 *       automatically" and can restrain a target.</li>
 *   <li>{@link #WIRE_EAGLE}: Irisviel's Shape ist Leben: wires transmuted "into a giant wiremesh
 *       eagle as a makeshift homunculus, capable of attacking targets"; she "may also use her weapon
 *       to immobilize her target".</li>
 *   <li>{@link #CREST_WORM}: the Matou's worm familiars (Zouken Matou: Specialties Crest Worms,
 *       Magecraft Familiar, Attribute Absorption).</li>
 *   <li>{@link #BLADE_WING_WORM} and {@link #GIANT_WORM}: Matou breeds (Phase 12, see the matou package).</li>
 *   <li>{@link #COMBAT_PUPPET}, {@link #EYE_AUTOMATON} and {@link #BRASS_BIRD}: Touko Aozaki's puppets
 *       (TYPE-MOON wiki, Touko Aozaki), built at the Doll-maker's Bench.</li>
 *   <li>{@link #TRIMMAU}: Kayneth's Volumen Hydrargyrum, reprogrammed by Lord El-Melloi II and
 *       Reines into "a multi-purpose maid golem": bodyguard, tracker ("identifying and tracking
 *       footprints"), worn as armour by Gray, and a figurine-sized part "sharing their senses".</li>
 * </ul>
 *
 * @param upkeep      Od per second drawn from the master
 * @param health      max health
 * @param flying      moves through the air
 * @param senses      the master can share its senses (see through it)
 * @param lifetime    ticks before it unravels, or -1 to last while fed
 */
public enum FamiliarKind {
    AMETHYST_OWL("amethyst_owl", 0.3f, 8f, true, true, -1, 0xCDBB8E),
    JADE_BIRD("jade_bird", 0.25f, 6f, true, true, -1, 0x5A3CD8),
    STORCH_RITTER("storch_ritter", 0.5f, 12f, true, true, -1, 0xE8E8F0),
    ZAHRE("zahre", 0.6f, 10f, true, false, -1, 0xE8E8F0),
    WIRE_EAGLE("wire_eagle", 0f, 20f, true, false, 30 * 20, 0xD8D8E0),
    CREST_WORM("crest_worm", 0f, 4f, false, false, 30 * 20, 0x1E2A4A),
    TRIMMAU("trimmau", 0.8f, 40f, false, true, -1, 0xC8CCD4),
    /** Kariya's specialty, hatched from Crest Worm cocoons (Phase 12). Upkeep, health and damage are gap-fills. */
    BLADE_WING_WORM("blade_wing_worm", 0.2f, 8f, true, false, -1, 0x3A2A3A),
    /** "Car-sized", cocooned in the Matou pit (Phase 12). Upkeep, health and damage are gap-fills. */
    GIANT_WORM("giant_worm", 0.5f, 60f, false, false, -1, 0x4A3438),
    /** Touko Aozaki's combat puppets, mass-produced "to serve as disposable fodder" (alchemy package). */
    COMBAT_PUPPET("combat_puppet", 0.1f, 24f, false, false, -1, 0xC8A882),
    /** Touko's "automata equipped with Mystic Eyes": the eye set into it gazes at its prey. */
    EYE_AUTOMATON("eye_automaton", 0.5f, 20f, false, false, -1, 0xB89070),
    /** Touko's "mechanical bird puppet Familiar made of brass and with eyes of rubies", sent "some distance away from her". */
    BRASS_BIRD("brass_bird", 0.2f, 6f, true, true, -1, 0xC8A040),
    /** The Projection Machine's "Ether Clump in the form of a monstrous cat that cannot be destroyed unless the suitcase is destroyed". */
    ETHER_CAT("ether_cat", 0.5f, 20f, false, false, -1, 0x2A2438);

    private final String id;
    public final float upkeep;
    public final float health;
    public final boolean flying;
    public final boolean senses;
    public final int lifetime;
    public final int color;

    FamiliarKind(String id, float upkeep, float health, boolean flying, boolean senses, int lifetime, int color) {
        this.id = id;
        this.upkeep = upkeep;
        this.health = health;
        this.flying = flying;
        this.senses = senses;
        this.lifetime = lifetime;
        this.color = color;
    }

    public String id() { return id; }

    public boolean temporary() { return lifetime > 0; }

    /** Guards and fighters seek out what threatens the master. */
    public boolean fights() {
        return this == STORCH_RITTER || this == ZAHRE || this == WIRE_EAGLE || this == TRIMMAU || worm()
                || this == COMBAT_PUPPET || this == EYE_AUTOMATON || this == ETHER_CAT;
    }

    /** The Matou's worms, on which "illusions do not work" (TYPE-MOON wiki, Zouken Matou). */
    public boolean worm() {
        return this == CREST_WORM || this == BLADE_WING_WORM || this == GIANT_WORM;
    }

    /** Scouts fly to where their master looks when ordered out. */
    public boolean scouts() {
        return this == AMETHYST_OWL || this == JADE_BIRD || this == STORCH_RITTER || this == BRASS_BIRD;
    }

    /** Built at the Doll-maker's Bench; picked up or dismissed, it goes back to being an item. */
    public boolean puppet() {
        return this == COMBAT_PUPPET || this == EYE_AUTOMATON || this == BRASS_BIRD;
    }
}
