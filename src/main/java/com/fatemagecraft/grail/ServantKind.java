package com.fatemagecraft.grail;

import java.util.Locale;

/**
 * The Fifth Holy Grail War's seven Servants with their canon parameters and class skills, as the TYPE-MOON
 * wiki gives them for Fate/stay night (Strength, Endurance, Agility, Mana, Luck, Noble Phantasm).
 * Their skins, skills and Noble Phantasms come one Servant per step. The tainted Grail (step 14) adds Saber
 * Alter and Angra Mainyu, after them so saved ordinals stand.
 */
public enum ServantKind {
    ARTORIA(ServantClass.SABER, "B C C B B C", 0xF2D675, "magic_resistance:A", "riding:B"),
    EMIYA(ServantClass.ARCHER, "D C C B E ?", 0xC8302A, "independent_action:B", "magic_resistance:D"),
    CU_CHULAINN(ServantClass.LANCER, "B C A C E B", 0x2A4A9A, "magic_resistance:C"),
    MEDUSA(ServantClass.RIDER, "C E B B D A+", 0x8A4ABF, "riding:A+", "magic_resistance:B", "independent_action:C"),
    MEDEA(ServantClass.CASTER, "E D C A+ B C", 0x6A3AAF, "item_construction:A", "territory_creation:A"),
    SASAKI_KOJIROU(ServantClass.ASSASSIN, "C E A+ E A ?", 0x4A5AAF, "presence_concealment:D"),
    HERACLES(ServantClass.BERSERKER, "A+ A A A B A", 0x5A4A3A, "mad_enhancement:B"),
    /**
     * Saber Alter (Grail War step 14): Artoria "consumed and blackened by the mud" (wiki "Artoria Pendragon Alter",
     * Fate/stay night parameters). Magic Resistance B, "lower than its original value"; Riding lost ("one can
     * consider the Riding ability lost"). Never summoned: an Artoria the black mud swallows becomes her.
     */
    ARTORIA_ALTER(ServantClass.SABER, "A A D A++ C A++", 0x8A1020, "magic_resistance:B"),
    /**
     * Angra Mainyu, Avenger (Grail War step 14; wiki "Angra Mainyu (Avenger)" parameters): "The weakest Servant, in
     * both name and reality". Class skills Avenger A, Oblivion Correction A, Self-Replenishment (Mana) E (kept as
     * ranks; their workings are left for later). Summoned only into a tainted world, with the Avesta.
     */
    ANGRA_MAINYU(ServantClass.AVENGER, "E E A D E+ C", 0x7A1414, "avenger:A", "oblivion_correction:A", "self_replenishment:E");

    public final ServantClass servantClass;
    public final Rank strength, endurance, agility, mana, luck, noblePhantasm;
    public final int color;
    private final String[] skills;

    ServantKind(ServantClass c, String params, int color, String... skills) {
        this.servantClass = c;
        String[] p = params.split(" ");
        strength = Rank.of(p[0]); endurance = Rank.of(p[1]); agility = Rank.of(p[2]);
        mana = Rank.of(p[3]); luck = Rank.of(p[4]); noblePhantasm = Rank.of(p[5]);
        this.color = color;
        this.skills = skills;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** The rank of a class skill, or null if this Servant lacks it. */
    public Rank skill(String name) {
        for (String s : skills) if (s.startsWith(name + ":")) return Rank.of(s.substring(name.length() + 1));
        return null;
    }

    /** Health, from Endurance [gap-fill: the scale; a player has 20]. */
    public double health() { return 40 + 24 * endurance.value(); }
    /** Melee damage, from Strength. */
    public double damage() { return 2 + 2.2 * strength.value(); }
    /** Speed, from Agility. */
    public double speed() { return 0.25 + 0.03 * agility.value(); }
    /** Armour, from Endurance. */
    public double armor() { return 2 * endurance.value(); }

    /**
     * Magic Resistance: the share of a magus's magecraft that does not land. Canon's A "cannot be harmed
     * by modern magi"; the numbers are gap-fills.
     */
    public float magicResistance() {
        Rank r = skill("magic_resistance");
        if (r == null) return 0;
        return Math.min(0.9f, 0.15f * (r.value() + 1));
    }

    /** Magical energy the Master pays each second to keep the Servant materialized (a Saber about 0.4, Heracles 0.9; a 30-circuit magus refills 0.8 Od a second) [gap-fill]. */
    public float upkeep() {
        float u = 0.1f + 0.015f * (strength.value() + endurance.value() + agility.value() + mana.value() + luck.value());
        return skill("mad_enhancement") != null ? u * 2 : u;   // Berserkers "cost a lot of magical energy"
    }
}
