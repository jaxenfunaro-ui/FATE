package com.fatemagecraft.client;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.OdVessel;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Client-only tooltip line: does this vessel resonate with <i>your</i> elements? Lives here,
 * not in the item, because it needs the local player's synced {@link MagusData}.
 */
final class VesselTooltips {
    private VesselTooltips() {}

    static void onTooltip(ItemTooltipEvent event) {
        if (event.getEntity() == null || !(event.getItemStack().getItem() instanceof OdVessel vessel)) return;
        Element element = vessel.resonance(event.getItemStack());
        if (element == null) return;
        MagusData data = ModAttachments.get(event.getEntity());
        if (!data.isAwakened()) return;
        boolean resonant = data.hasElement(element) || data.isAverageOne();
        event.getToolTip().add(resonant
                ? Component.translatable("tooltip.fatemagecraft.resonant").withStyle(ChatFormatting.GREEN)
                : Component.translatable("tooltip.fatemagecraft.dissonant").withStyle(ChatFormatting.DARK_GRAY));
    }
}
