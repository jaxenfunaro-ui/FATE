package com.fatemagecraft.magus;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

import java.util.function.IntFunction;

/**
 * Origin (起源): the primal impulse a soul carries from the Root, which shapes its nature. Most people
 * never become conscious of theirs; an awakened Origin bends a magus's Magecraft toward it.
 *
 * <p>Passive traits and Origin-specific crafts (e.g. Tracing for {@link #SWORD}) are implemented in
 * the Magecraft phase; this enum only carries identity and lookup data.
 */
public enum Origin implements StringRepresentable {
    /** Origin exists but has not been awakened — no gameplay effect. The common case. */
    UNAWAKENED(0, "unawakened"),
    /** Emiya Shirou. Unlocks Tracing (投影 → 解析/複製). */
    SWORD(1, "sword"),
    /** Emiya Kiritsugu (切断と結合). Basis of Origin Bullets. */
    SEVERING_AND_BINDING(2, "severing_and_binding"),
    /** Consumption (消費). */
    CONSUMPTION(3, "consumption"),
    /** Araya Souren (静止). */
    STAGNATION(4, "stagnation"),
    /** Ryougi Shiki (虚無). */
    NOTHINGNESS(5, "nothingness"),
    /** Prohibition (禁忌). */
    PROHIBITION(6, "prohibition");

    public static final Codec<Origin> CODEC = StringRepresentable.fromEnum(Origin::values);
    private static final IntFunction<Origin> BY_ID = ByIdMap.continuous(Origin::id, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, Origin> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Origin::id);

    private final int id;
    private final String name;

    Origin(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int id() { return id; }
    public boolean isAwakened() { return this != UNAWAKENED; }
    public String translationKey() { return "origin.fatemagecraft." + name; }

    @Override
    public String getSerializedName() { return name; }
}
