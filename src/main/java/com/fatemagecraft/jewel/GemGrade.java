package com.fatemagecraft.jewel;

import com.fatemagecraft.magus.Element;
import org.jspecify.annotations.Nullable;

/**
 * Jewel grades for Jewel Magecraft (宝石魔術). Gems are ideal vessels because they have held
 * people's thoughts and value for centuries. That accumulated meaning lets them store Magical
 * Energy for a long time without it leaking away. Grade sets capacity; colour sets elemental
 * resonance.
 *
 * <p>Quartz and Diamond are colourless and resonate with no single element. Diamond's purity
 * means it loses none of its charge to element mismatch, but it gets no resonance bonus either.
 */
public enum GemGrade {
    QUARTZ("quartz", 50f, null, 0xE8E2D8),
    AMETHYST("amethyst", 150f, Element.ETHER, 0xA46BE0),
    TOPAZ("topaz", 250f, Element.EARTH, 0xE8A83A),
    EMERALD("emerald", 300f, Element.WIND, 0x3ACF72),
    SAPPHIRE("sapphire", 400f, Element.WATER, 0x3A63E0),
    RUBY("ruby", 400f, Element.FIRE, 0xE0304A),
    DIAMOND("diamond", 1000f, null, 0xBFF4F2),
    /**
     * Jade: Tokiomi and Rin Tohsaka make bird familiars from it (TYPE-MOON wiki, Jewel Magecraft).
     * Canon gives it no element or capacity, so it is colourless here with a mid capacity.
     */
    JADE("jade", 200f, null, 0x3FAF7A);

    private final String name;
    private final float capacity;
    private final @Nullable Element element;
    private final int color;

    GemGrade(String name, float capacity, @Nullable Element element, int color) {
        this.name = name;
        this.capacity = capacity;
        this.element = element;
        this.color = color;
    }

    public String id() { return name; }
    /** Maximum prana the gem can hold. */
    public float capacity() { return capacity; }
    /** The element this gem resonates with, or {@code null} for colourless stones. */
    public @Nullable Element element() { return element; }
    public int color() { return color; }
}
