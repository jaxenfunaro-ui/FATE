package com.fatemagecraft.field;

import net.minecraft.util.StringRepresentable;

/**
 * What a Bounded Field (結界) does. TYPE-MOON wiki: "a Bounded Field is a barrier that separates
 * the inside from the outside"; its uses include alarms ("the Emiya residence has a Bounded Field
 * that only rings like an alarm bell when someone with ill intent enters"), keeping things out,
 * and People-Clearing fields that turn attention away.
 *
 * @param upkeep prana per second while the field is up
 * @param color  boundary shimmer colour
 */
public enum BoundedFieldMode implements StringRepresentable {
    /** Dormant: no upkeep, no effect. */
    OFF("off", 0f, 0x8A8070),
    /** Rings for the owner when a hostile mob or another player crosses in; marks the intruder. */
    ALARM("alarm", 0.2f, 0xE7C15C),
    /** Thrusts hostile mobs back out across the boundary and weighs on trespassing players. */
    REPEL("repel", 0.6f, 0xE2364C),
    /** People-Clearing (人払い): nothing outside can fix its attention on anyone inside. */
    CONCEAL("conceal", 0.4f, 0x9A6CFF);

    private final String name;
    public final float upkeep;
    public final int color;

    BoundedFieldMode(String name, float upkeep, int color) {
        this.name = name;
        this.upkeep = upkeep;
        this.color = color;
    }

    public BoundedFieldMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
