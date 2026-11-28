package com.fatemagecraft.magus;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

import java.util.function.IntFunction;

/**
 * Aria (詠唱) length. Each "count" is one chant segment; longer chants deepen the Mystery of the
 * resulting Magecraft. A Magic Crest stores pre-built formulae and shortens the required count.
 *
 * <p>Longer chants are also the efficient way to cast: a Full Aria triples the Mystery for well
 * under three times the prana. The price is time, during which a hit breaks the chant.
 */
public enum AriaTier {
    NONE(0, 0, 0.0f, 0.0f),
    /** 一工程 (Single-Action): a single word or gesture — the bare trigger. */
    SINGLE_ACTION(1, 1, 1.0f, 1.0f),
    /** 一小節 (Single-Line / one verse). */
    SINGLE_LINE(2, 3, 1.6f, 1.3f),
    /** 十節 / full aria (ten-count chant). */
    FULL_ARIA(3, 10, 3.0f, 1.8f);

    private static final IntFunction<AriaTier> BY_ID = ByIdMap.continuous(AriaTier::id, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, AriaTier> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, AriaTier::id);
    public static final Codec<AriaTier> CODEC = Codec.INT.xmap(BY_ID::apply, AriaTier::id);

    private final int id;
    private final int count;
    private final float mysteryMultiplier;
    private final float costMultiplier;

    AriaTier(int id, int count, float mysteryMultiplier, float costMultiplier) {
        this.id = id;
        this.count = count;
        this.mysteryMultiplier = mysteryMultiplier;
        this.costMultiplier = costMultiplier;
    }

    public int id() { return id; }
    /** Number of chant segments required. */
    public int count() { return count; }
    /** Multiplier applied to a craft's base Mystery and potency. */
    public float mysteryMultiplier() { return mysteryMultiplier; }
    /** Multiplier applied to a craft's prana cost. Grows slower than the Mystery. */
    public float costMultiplier() { return costMultiplier; }

    public String translationKey() { return "aria.fatemagecraft." + name().toLowerCase(java.util.Locale.ROOT); }

    /** Next chantable length, cycling Single-Action → Single-Line → Full Aria. */
    public AriaTier next() {
        return switch (this) {
            case SINGLE_ACTION -> SINGLE_LINE;
            case SINGLE_LINE -> FULL_ARIA;
            default -> SINGLE_ACTION;
        };
    }
}
