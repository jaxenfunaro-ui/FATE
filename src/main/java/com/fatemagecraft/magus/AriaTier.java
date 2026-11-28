package com.fatemagecraft.magus;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

import java.util.function.IntFunction;

/**
 * Aria (詠唱) length. Each "count" is one chant segment; longer chants deepen the Mystery of the
 * resulting Magecraft. A Magic Crest stores pre-built formulae and shortens the required count.
 */
public enum AriaTier {
    NONE(0, 0, 0.0f),
    /** 一工程 (Single-Action): a single word or gesture — the bare trigger. */
    SINGLE_ACTION(1, 1, 1.0f),
    /** 一小節 (Single-Line / one verse). */
    SINGLE_LINE(2, 3, 1.6f),
    /** 十節 / full aria (ten-count chant). */
    FULL_ARIA(3, 10, 3.0f);

    private static final IntFunction<AriaTier> BY_ID = ByIdMap.continuous(AriaTier::id, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, AriaTier> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, AriaTier::id);

    private final int id;
    private final int count;
    private final float mysteryMultiplier;

    AriaTier(int id, int count, float mysteryMultiplier) {
        this.id = id;
        this.count = count;
        this.mysteryMultiplier = mysteryMultiplier;
    }

    public int id() { return id; }
    /** Number of chant segments required. */
    public int count() { return count; }
    /** Multiplier applied to a craft's base Mystery and potency. */
    public float mysteryMultiplier() { return mysteryMultiplier; }
}
