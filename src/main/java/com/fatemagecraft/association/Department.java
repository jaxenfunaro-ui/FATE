package com.fatemagecraft.association;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.Magecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.Set;

/**
 * The Clock Tower's twelve Departments (TYPE-MOON wiki, "Clock Tower"), each with its second name,
 * its Lord's family and that family's Faction, as the wiki's table gives them. "The majority of the
 * magi begin their studies at General Fundamentals ... and then move on to other Faculties";
 * "particularly talented students can ... switch faculties repeatedly". Policies split off in the
 * 1700s and is not a faculty one enrolls in.
 *
 * <p>Gap-fill: what each faculty's teaching does for its students. Most make the crafts of their
 * field cheaper to chant ({@link #CHEAPER}; for Individual Fundamentals, the crafts of one's own
 * Origin); General Fundamentals speeds study, Lore reads ancient
 * tomes at full speed, Astromancy makes every craft cheaper at night, Modern Magecraft Theory makes
 * engraving a crest cost a level less, and Archaeology finds Albion's bubbles twice as often and
 * holds them open twice as long (see {@link Albion}). Necromancy "falls under two other Magecraft Systems,
 * Spiritual Evocation and Curses" (wiki, "Necromancy"), so both teach it; Quoth the Raven is Spiritual
 * Evocation outright.
 */
public enum Department {
    GENERAL_FUNDAMENTALS("Mystile", "Trambelio", Faction.DEMOCRATIC),
    INDIVIDUAL_FUNDAMENTALS("Solonea", "Solonea", Faction.NEUTRAL),
    SPIRITUAL_EVOCATION("Eulyphis", "Eulyphis", Faction.ARISTOCRATIC, "spirit_lantern", "imaginary_shadow", "quoth_the_raven",
            "raise_corpse", "cobble_the_dead", "psychoscopy", "erase_traces", "plunder_crest", "bite_and_curse"),
    MINERALOGY("Kischur", "Meluastea", Faction.NEUTRAL, "jewel_burst", "jewel_barrier", "jewel_healing", "jewel_familiar", "transmutation"),
    ZOOLOGY("Chimera", "Gaiuslink", Faction.ARISTOCRATIC, "familiar_binding", "shape_ist_leben", "crest_worms", "engel_lied"),
    LORE("Brishisan", "Brishisan", Faction.NEUTRAL),
    BOTANY("Yumina", "Archelot", Faction.ARISTOCRATIC, "earthen_bind", "torrent", "sacrifice",
            "raven_feather", "hunt_prey", "concealment", "lethal_poison", "amplify_pain", "loan_of_misfortune", "curse_return",
            "jet_method", "ether_sail", "touko_travel", "goblin_nest"),
    ASTROMANCY("Animusphere", "Animusphere", Faction.ARISTOCRATIC, "fortune", "turn_of_fate", "meteor_shower"),
    CREATION("Valuay", "Valualeta", Faction.DEMOCRATIC, "reinforcement", "projection", "unlimited_blade_works"),
    CURSES("Jigmarie", "Jigmarie", Faction.NEUTRAL, "gandr",
            "raise_corpse", "cobble_the_dead", "psychoscopy", "erase_traces", "plunder_crest", "bite_and_curse", "sacrifice",
            "raven_feather", "hunt_prey", "concealment", "lethal_poison", "amplify_pain", "loan_of_misfortune", "curse_return",
            "jet_method", "ether_sail", "touko_travel"),
    ARCHAEOLOGY("Meluastea", "Meluastea", Faction.NEUTRAL, "phantasm_overload", "ether_fill", "jewel_flight"),
    MODERN_MAGECRAFT_THEORY("Norwich", "El-Melloi", Faction.ARISTOCRATIC, "decipher");

    public enum Faction {
        ARISTOCRATIC, DEMOCRATIC, NEUTRAL;
        public String translationKey() { return "faction.fatemagecraft." + name().toLowerCase(Locale.ROOT); }
    }

    /** What a faculty's crafts cost to chant, and every craft at night for Astromancy. */
    public static final float CHEAPER = 0.8f;
    /** General Fundamentals' study speed. */
    public static final float STUDY = 1.25f;

    private final String alias, lord;
    private final Faction faction;
    private final Set<Identifier> crafts;

    Department(String alias, String lord, Faction faction, String... crafts) {
        this.alias = alias;
        this.lord = lord;
        this.faction = faction;
        this.crafts = java.util.Arrays.stream(crafts).map(c -> Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, c))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public String alias() { return alias; }
    public String lord() { return lord; }
    public Faction faction() { return faction; }
    /** The crafts of this faculty's field, which its students chant cheaper. */
    public Set<Identifier> crafts() { return crafts; }
    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "department.fatemagecraft." + id(); }

    public static Department of(String id) {
        for (Department d : values()) if (d.id().equals(id)) return d;
        return GENERAL_FUNDAMENTALS;
    }

    /** The member's faculty; null for an outsider. */
    public static Department of(ServerPlayer p) {
        AssociationState s = Admission.state(p);
        return s.member() ? of(s.department()) : null;
    }

    /** Multiplier on what a craft costs this magus to chant. */
    public static float costFactor(ServerPlayer p, Magecraft craft) {
        Department d = of(p);
        if (d == null) return 1f;
        boolean night = d == ASTROMANCY && p.level().isDarkOutside();
        boolean origin = d == INDIVIDUAL_FUNDAMENTALS && craft.origin() != null;
        return night || origin || d.crafts.contains(craft.id()) ? CHEAPER : 1f;
    }

    /** Multiplier on study speed; Lore also cancels the ancient tome's slowness. */
    public static float studyFactor(ServerPlayer p, boolean ancient) {
        Department d = of(p);
        float lecture = d != MODERN_MAGECRAFT_THEORY && ModernTheory.taught(p) ? ModernTheory.TEACHING : 1f;   // El-Melloi II's classroom
        if (d == GENERAL_FUNDAMENTALS) return STUDY * lecture;
        if (d == LORE && ancient) return 1f / 0.75f * lecture;
        return lecture;
    }

    /** Levels saved when engraving a crest. */
    public static int engraveDiscount(ServerPlayer p) {
        return of(p) == MODERN_MAGECRAFT_THEORY ? 1 : 0;
    }
}
