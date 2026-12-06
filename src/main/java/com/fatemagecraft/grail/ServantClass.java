package com.fatemagecraft.grail;

/**
 * The seven classes of the Fuyuki system, the vessels "prepared beforehand" (TYPE-MOON wiki "Servant").
 * Each carries the class skills canon gives it; their ranks are per Servant ({@link ServantKind}).
 */
public enum ServantClass {
    SABER, ARCHER, LANCER, RIDER, CASTER, ASSASSIN, BERSERKER;

    public String key() { return "servant_class.fatemagecraft." + name().toLowerCase(java.util.Locale.ROOT); }
}
