package com.fatemagecraft.magecraft.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Data Component: this item is a Projection (投影) and will fade.
 *
 * @param expiresAt server game time at which the copy breaks apart
 * @param traced    made by Tracing (a faithful copy with enchantments) rather than plain Projection
 */
public record Projected(long expiresAt, boolean traced) {
    public static final Codec<Projected> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("expires_at").forGetter(Projected::expiresAt),
            Codec.BOOL.optionalFieldOf("traced", false).forGetter(Projected::traced)
    ).apply(i, Projected::new));

    public static final StreamCodec<ByteBuf, Projected> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Projected::expiresAt,
            ByteBufCodecs.BOOL, Projected::traced,
            Projected::new);

    /** Traced copies "seemingly indefinitely" stay (TYPE-MOON wiki, Projection): they never reach this. */
    public static final long NEVER = Long.MAX_VALUE / 4;

    public boolean expiredAt(long gameTime) {
        return gameTime >= expiresAt;
    }
}
