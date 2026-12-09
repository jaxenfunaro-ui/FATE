package com.fatemagecraft.magic;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * The five True Magics. TYPE-MOON wiki ("Magic"): Magic is "the actualization of events that are
 * impossible to reproduce in a certain era ... even if given an infinite amount of time and resources".
 * First: unnamed, "possibly associated with the Denial of Nothingness" (Yumina). Second: Kaleidoscope,
 * the Operation of Parallel Worlds (Zelretch). Third: Heaven's Feel, the Materialization of the Soul.
 * Fourth: unknown, "it definitely exists". Fifth: Magic Blue, the Retrograde Canal (Aoko Aozaki).
 */
public enum TrueMagic implements StringRepresentable {
    FIRST(0xF4F1E6), SECOND(0xB9A2F0), THIRD(0xF2D675), FOURTH(0x8A8A99), FIFTH(0x3A6BF2);

    public static final Codec<TrueMagic> CODEC = StringRepresentable.fromEnum(TrueMagic::values);

    public final int color;

    TrueMagic(int color) { this.color = color; }

    @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }

    public Component title() { return Component.translatable("magic.fatemagecraft." + getSerializedName()); }
}
