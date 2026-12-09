package com.fatemagecraft.grail;

/**
 * The seven classes of the Fuyuki system, the vessels "prepared beforehand" (TYPE-MOON wiki "Servant").
 * Each carries the class skills canon gives it; their ranks are per Servant ({@link ServantKind}).
 */
public enum ServantClass {
    SABER, ARCHER, LANCER, RIDER, CASTER, ASSASSIN, BERSERKER,
    /**
     * An Extra class, outside the seven: "a special container created only for" Angra Mainyu by the Einzbern in the
     * Third War, "Replacing the Berserker class" (wiki "Angra Mainyu (Avenger)"). No seat of its own in a War.
     */
    AVENGER;

    /** The seven a War seats. */
    public boolean seated() { return this != AVENGER; }

    public String key() { return "servant_class.fatemagecraft." + name().toLowerCase(java.util.Locale.ROOT); }
}
