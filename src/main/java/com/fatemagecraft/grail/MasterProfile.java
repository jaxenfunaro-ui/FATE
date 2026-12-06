package com.fatemagecraft.grail;

import java.util.Locale;

/**
 * Who an {@link NpcMaster} is: the Fifth War's Masters as the TYPE-MOON wiki gives them ("Fifth Holy Grail
 * War"), each with the Servant they summoned, and the common magus who answered some other War's call.
 * <ul>
 *   <li>Rin Tohsaka, Archer: Gandr, "fired like a machine gun", and her jewels.</li>
 *   <li>Shinji Matou, Rider, through the Book of False Attendant: no magus, he fights not at all. Sakura is
 *       Rider's true Master and supplies her; left out here (the Black Grail is out of scope).</li>
 *   <li>Illyasviel von Einzbern, Berserker: Heracles at full strength needs her vast circuits.</li>
 *   <li>Souichirou Kuzuki, Caster: no magus, an assassin's fists, "Snake", Reinforced by Caster.</li>
 *   <li>Kirei Kotomine, Lancer (taken from Bazett): Black Keys and Bajiquan.</li>
 *   <li>Bazett Fraga McRemitz, Lancer (before Kirei took him): runes and a boxer's fists.</li>
 *   <li>Shirou Emiya, Saber: Reinforcement, and too little energy to supply her (canon).</li>
 * </ul>
 * Gap-fills: every number; Kuzuki's and Shinji's seals (none: Caster holds Kuzuki's side, Sakura Shinji's);
 * Kuzuki's and Shinji's store standing in for Caster's Temple and for Sakura; Kirei kept at three seals though
 * he holds the Overseer's store; Illya fighting through Berserker alone (her Engel Lied familiars want a player
 * to own them); Shirou with fists, not Tracing, until the War needs more of him; Bazett without Fragarach's
 * counter.
 */
public enum MasterProfile {
    RIN(ServantKind.EMIYA, Style.GANDR, 400, 2.0f, 20, 3, 3, 1f),
    SHINJI(ServantKind.MEDUSA, Style.NONE, 200, 1.5f, 16, 2, 0, 1f),
    ILLYA(ServantKind.HERACLES, Style.NONE, 1000, 4.0f, 20, 2, 3, 0.75f),
    KUZUKI(ServantKind.MEDEA, Style.FISTS, 150, 1.5f, 30, 9, 0, 1f),
    KIREI(ServantKind.CU_CHULAINN, Style.BLACK_KEYS, 300, 2.0f, 40, 8, 3, 1f),
    BAZETT(ServantKind.CU_CHULAINN, Style.RUNES, 300, 2.0f, 36, 7, 3, 1f),
    SHIROU(ServantKind.ARTORIA, Style.FISTS, 60, 0.4f, 20, 4, 3, 1f),
    /** A common magus; its Servant drawn by affinity, its look one of {@link #MAGUS_LOOKS}. */
    MAGUS(null, Style.GANDR, 200, 1.5f, 24, 3, 3, 1f);

    /** How an NPC Master fights for itself. */
    public enum Style { NONE, GANDR, FISTS, BLACK_KEYS, RUNES }

    /**
     * A common magus's body per look, two or three skins each [gap-fill: generic Association magi, none of them
     * anyone in canon]: the long coat, a suit, an elder's robe and staff, a gentlewoman's dress.
     */
    private static final String[] MAGUS_BODIES = {"magus", "magus", "magus", "magus_suit", "magus_suit", "magus_robe", "magus_robe", "magus_dress", "magus_dress"};

    public static final int MAGUS_LOOKS = MAGUS_BODIES.length;

    /** The rig ({@code master_<body>}) a common magus of this look wears. */
    public static String magusBody(int look) { return MAGUS_BODIES[Math.floorMod(look, MAGUS_LOOKS)]; }

    /** The canon Servant, or null to draw one. */
    public final ServantKind servant;
    public final Style style;
    public final float prana, regen;
    public final double health, damage;
    public final int seals;
    public final float scale;

    MasterProfile(ServantKind servant, Style style, float prana, float regen, double health, double damage, int seals, float scale) {
        this.servant = servant; this.style = style; this.prana = prana; this.regen = regen;
        this.health = health; this.damage = damage; this.seals = seals; this.scale = scale;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public boolean canon() { return this != MAGUS; }

    public static MasterProfile byId(String id) {
        for (MasterProfile p : values()) if (p.id().equals(id)) return p;
        return MAGUS;
    }
}
