package com.fatemagecraft.mysticcode;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Data Component shared by every Mystic Code (礼装): its own Od reservoir, whether it is awake,
 * and a code-specific mode index (e.g. Volumen Hydrargyrum's guard / seek).
 */
public record MysticCodeState(float storedOd, boolean active, int mode) {
    public static final MysticCodeState EMPTY = new MysticCodeState(0f, false, 0);

    public static final Codec<MysticCodeState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.floatRange(0f, Float.MAX_VALUE).optionalFieldOf("stored_od", 0f).forGetter(MysticCodeState::storedOd),
            Codec.BOOL.optionalFieldOf("active", false).forGetter(MysticCodeState::active),
            Codec.INT.optionalFieldOf("mode", 0).forGetter(MysticCodeState::mode)
    ).apply(i, MysticCodeState::new));

    public static final StreamCodec<ByteBuf, MysticCodeState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, MysticCodeState::storedOd,
            ByteBufCodecs.BOOL, MysticCodeState::active,
            ByteBufCodecs.VAR_INT, MysticCodeState::mode,
            MysticCodeState::new);

    public MysticCodeState withOd(float od) { return new MysticCodeState(Math.max(0, od), active, mode); }
    public MysticCodeState withActive(boolean a) { return new MysticCodeState(storedOd, a, mode); }
    public MysticCodeState withMode(int m) { return new MysticCodeState(storedOd, active, m); }
}
