package com.fatemagecraft.magecraft.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Data Component: Reinforcement (強化) laid on an item.
 *
 * @param level     stacked reinforcement levels; each adds +20% melee damage on a weapon or
 *                  −5% damage taken on worn armour
 * @param expiresAt server game time at which the reinforcement lapses
 */
public record Reinforced(int level, long expiresAt) {
    public static final Codec<Reinforced> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("level").forGetter(Reinforced::level),
            Codec.LONG.fieldOf("expires_at").forGetter(Reinforced::expiresAt)
    ).apply(i, Reinforced::new));

    public static final StreamCodec<ByteBuf, Reinforced> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Reinforced::level,
            ByteBufCodecs.VAR_LONG, Reinforced::expiresAt,
            Reinforced::new);

    public boolean activeAt(long gameTime) {
        return level > 0 && gameTime < expiresAt;
    }
}
