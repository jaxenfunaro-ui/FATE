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
    CONCEAL("conceal", 0.4f, 0x9A6CFF),
    /** Norikata Emiya's field: time inside runs twice as fast (circles only, see {@link com.fatemagecraft.emiya.TimeField}). */
    TIME_ACCEL("time_accel", 2f, com.fatemagecraft.emiya.TimeField.ACCEL_COLOR),
    /** Norikata Emiya's field: time inside all but stops; nothing ages (circles only). */
    TIME_STAGNATE("time_stagnate", 1.5f, com.fatemagecraft.emiya.TimeField.STAGNATE_COLOR),
    /** Araya's barrier "isolated from space": nothing crosses either way but its owner (circles only, see {@link Isolation}). [gap-fill] its upkeep. */
    ISOLATE("isolate", 1f, Isolation.COLOR),
    /** The Ainsworth's field specialised in Displacement: an intruder is set straight out the far side (circles only, see {@link Displacement}). [gap-fill] its upkeep. */
    DISPLACE("displace", 0.8f, Displacement.COLOR);

    private final String name;
    public final float upkeep;
    public final int color;

    BoundedFieldMode(String name, float upkeep, int color) {
        this.name = name;
        this.upkeep = upkeep;
        this.color = color;
    }

    /** The Emiya time modes, which only a circle raised by one who knows Time Alteration can take. */
    public boolean time() {
        return this == TIME_ACCEL || this == TIME_STAGNATE;
    }

    public BoundedFieldMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
