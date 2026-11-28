package com.fatemagecraft.magecraft;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * A unit of Thaumaturgy (a "craft"), registered in {@link ModMagecraft#REGISTRY}.
 *
 * <p>This phase only needs the Jewel side: what a craft does when released from a gem. Chanted
 * casting (Aria → PranaService → effect) will use the same registry in the chanting phase, so
 * crafts inscribed into gems, stored in Magic Crests and learnt by players are all the same objects.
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

    public @Nullable Element element() { return element; }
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
