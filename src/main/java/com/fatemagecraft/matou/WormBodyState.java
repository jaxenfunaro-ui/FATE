package com.fatemagecraft.matou;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

import java.util.Optional;

/**
 * A player whose body has become worms (see {@link WormBody}).
 *
 * @param active    the body is worms
 * @param soul      where the main-body worm holding the soul is hidden, once set down
 * @param scattered struck down and scattered into Blood Worms, waiting to devour a body
 * @param soulTicks how long the soul has lived in the worms (it decays with time)
 */
public record WormBodyState(boolean active, Optional<GlobalPos> soul, boolean scattered, int soulTicks) {
    public static final WormBodyState NONE = new WormBodyState(false, Optional.empty(), false, 0);

    public static final MapCodec<WormBodyState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("active", false).forGetter(WormBodyState::active),
            GlobalPos.CODEC.optionalFieldOf("soul").forGetter(WormBodyState::soul),
            Codec.BOOL.optionalFieldOf("scattered", false).forGetter(WormBodyState::scattered),
            Codec.INT.optionalFieldOf("soul_ticks", 0).forGetter(WormBodyState::soulTicks)
    ).apply(i, WormBodyState::new));

    public int decay() { return soulTicks / 24000; }

    public WormBodyState withSoul(Optional<GlobalPos> s) { return new WormBodyState(active, s, scattered, soulTicks); }
    public WormBodyState withScattered(boolean s) { return new WormBodyState(active, soul, s, soulTicks); }
    public WormBodyState withSoulTicks(int t) { return new WormBodyState(active, soul, scattered, t); }
}
