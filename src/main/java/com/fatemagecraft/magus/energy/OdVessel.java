package com.fatemagecraft.magus.energy;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * An item that can hold Od poured into it by a magus: Magecraft Gems and Mystic Codes. Od
 * infusion ({@link com.fatemagecraft.jewel.OdInfusion}) works on any item implementing this.
 */
public interface OdVessel {
    /** A vessel within this much of capacity counts as full (upkeep trickle must not re-trigger infusion). */
    float SATURATION_SLACK = 1f;

    float capacity(ItemStack stack);

    float storedOd(ItemStack stack);

    /** Writes the new amount back to the stack's Data Component, clamped to capacity. */
    void setStoredOd(ItemStack stack, float od);

    /** Element this vessel resonates with, or {@code null} if it is colourless. */
    default @Nullable Element resonance(ItemStack stack) { return null; }

    default boolean resonatesWith(ItemStack stack, MagusData data) {
        Element e = resonance(stack);
        return e != null && (data.hasElement(e) || data.isAverageOne());
    }

    default float saturation(ItemStack stack) {
        float cap = capacity(stack);
        return cap <= 0 ? 0 : storedOd(stack) / cap;
    }

    default boolean isSaturated(ItemStack stack) {
        return storedOd(stack) >= capacity(stack) - SATURATION_SLACK;
    }
}
