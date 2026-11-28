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

    /** Reinforcement and Projection state on any item, with time left. */
    private static void magecraftLines(ItemTooltipEvent event) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        var stack = event.getItemStack();
        var proj = stack.get(com.fatemagecraft.registry.ModDataComponents.PROJECTED.get());
        if (proj != null) {
            event.getToolTip().add(Component.translatable(proj.traced() ? "tooltip.fatemagecraft.traced" : "tooltip.fatemagecraft.projected",
                    Math.max(0, (proj.expiresAt() - now) / 20)).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        }
        var r = stack.get(com.fatemagecraft.registry.ModDataComponents.REINFORCED.get());
        if (r != null && r.activeAt(now)) {
            event.getToolTip().add(Component.translatable("tooltip.fatemagecraft.reinforced", r.level(),
                    (r.expiresAt() - now) / 20).withStyle(ChatFormatting.AQUA));
        }
    }

    static void onTooltip(ItemTooltipEvent event) {
        magecraftLines(event);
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
