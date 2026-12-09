package com.fatemagecraft.magecraft;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * A unit of Thaumaturgy (a "craft"), registered in {@link ModMagecraft#REGISTRY}.
 *
 * <p>A craft can be released from a gem ({@link #discharge}) and, if {@link #chantable()}, sung with
 * an Aria ({@link #cast}). Crafts inscribed into gems, stored in Magic Crests and learnt by players
 * are all the same objects.
 */
public abstract class Magecraft {

    /** Where a jewel discharge lands. */
    public enum Target {
        /** The gem breaks in the caster's hand and the effect centres on them. */
        SELF,
        /** The gem is flung; the effect centres on what the caster is looking at. */
        AIMED
    }

    private final @Nullable Element element;
    private final float inscriptionCost;
    private final Target target;

    protected Magecraft(@Nullable Element element, float inscriptionCost, Target target) {
        this.element = element;
        this.inscriptionCost = inscriptionCost;
        this.target = target;
    }

    /** Release the craft using prana stored in a gem. No Aria, and no circuit output cap. */
    public abstract void discharge(JewelContext ctx);

    // ---- Chanted casting (Aria → PranaService → effect) ----

    /** The longest Aria the craft takes; a longer one chosen is sung at this length (runes are carved, not sung). */
    public com.fatemagecraft.magus.AriaTier maxAria() { return com.fatemagecraft.magus.AriaTier.FULL_ARIA; }

    /** Whether the craft can be sung with an Aria. Pure jewel crafts only work from a gem. */
    public boolean chantable() { return false; }

    /**
     * Base prana for one chanted cast, before the Aria cost multiplier, element discount, circuit
     * quality and Mystic Codes (all applied by {@link com.fatemagecraft.magus.energy.PranaService}).
     * May depend on the caster's situation (e.g. what Tracing would copy).
     */
    public float castCost(CastContext.Preview preview) { return 0f; }

    /** Performs the craft after the chant completed and its cost was paid. */
    public void cast(CastContext ctx) {}

    public @Nullable Element element() { return element; }
    /** The Origin a craft answers to (only a magus of that Origin can cast it), or null. */
    public com.fatemagecraft.magus.@Nullable Origin origin() { return null; }
    /** Prana the magus spends to engrave this craft into a gem at a Magecraft Table. */
    public float inscriptionCost() { return inscriptionCost; }
    public Target target() { return target; }

    public Identifier id() {
        return ModMagecraft.REGISTRY.getKey(this);
    }

    public Component displayName() {
        return Component.translatable(id().toLanguageKey("magecraft"));
    }
}
