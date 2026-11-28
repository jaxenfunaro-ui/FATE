package com.fatemagecraft.magus;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

import java.util.function.IntFunction;

/**
 * Elemental alignment (属性). The Five Great Elements (五大元素) of Western thaumaturgy, plus the
 * rare alignments that sit outside that scheme.
 *
 * <p>A magus may hold more than one element (e.g. dual Wind/Water). Holding all five Great
 * Elements is the exceedingly rare "Average One" (五大元素使い) — see {@link MagusData#isAverageOne()}.
 *
 * <p>Note on canon: {@link #AVALON} is not a canonical elemental alignment — Avalon is a Noble
 * Phantasm / conceptual weapon. It is kept because it was requested, and is flagged {@link #canonical()}
 * {@code false} so later phases can gate it behind a config.
 */
public enum Element implements StringRepresentable {
    FIRE(0, "fire", true, true, 0xE8542C),
    WATER(1, "water", true, true, 0x3A8EE6),
    EARTH(2, "earth", true, true, 0x9C7A3C),
    WIND(3, "wind", true, true, 0x9FE0C8),
    ETHER(4, "ether", true, true, 0xC9B8FF),
    /** Emiya Shirou's alignment: everything he works is drawn toward the concept of "sword". */
    SWORD(5, "sword", false, true, 0xB8C4CC),
    /** Imaginary Numbers / Hollow (虚数): Matou (Tohsaka) Sakura's alignment. Extremely rare. */
    HOLLOW(6, "hollow", false, true, 0x2A1E3A),
    /** Non-canonical; see class docs. */
    AVALON(7, "avalon", false, false, 0xF2D675);

    public static final Codec<Element> CODEC = StringRepresentable.fromEnum(Element::values);
    private static final IntFunction<Element> BY_ID = ByIdMap.continuous(Element::id, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, Element> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Element::id);

    private final int id;
    private final String name;
    private final boolean greatElement;
    private final boolean canonical;
    private final int color;

    Element(int id, String name, boolean greatElement, boolean canonical, int color) {
        this.id = id;
        this.name = name;
        this.greatElement = greatElement;
        this.canonical = canonical;
        this.color = color;
    }

    public int id() { return id; }
    public boolean isGreatElement() { return greatElement; }
    public boolean canonical() { return canonical; }
    public int color() { return color; }
    public String translationKey() { return "element.fatemagecraft." + name; }

    @Override
    public String getSerializedName() { return name; }
}
