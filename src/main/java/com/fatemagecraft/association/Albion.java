package com.fatemagecraft.association;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * When Albion's bubbles surface (see {@link AlbionBubble}). Gap-fills: only in the overworld's deep
 * dark (below {@link #DEPTH}), a {@link #CHANCE} chance a minute for a magus, one bubble at a time
 * within {@link #SPACING} blocks, open for {@link #DURATION} ticks. Archaeology, the faculty that
 * excavates, finds them twice as often and they hold twice as long for its students.
 */
public final class Albion {
    private Albion() {}

    public static final int DEPTH = 0, CHECK_TICKS = 1200, DURATION = 3600, SPACING = 96;
    public static final float CHANCE = 0.08f;

    public static boolean archaeologist(ServerPlayer p) {
        return Department.of(p) == Department.ARCHAEOLOGY;
    }

    public static void tick(ServerPlayer p) {
        if (p.tickCount % CHECK_TICKS != 0 || p.level().dimension() != Level.OVERWORLD || p.getY() >= DEPTH
                || !com.fatemagecraft.registry.ModAttachments.get(p).isAwakened() || p.isSpectator()) return;
        boolean digger = archaeologist(p);
        if (p.getRandom().nextFloat() >= CHANCE * (digger ? 2 : 1)) return;
        if (!p.level().getEntitiesOfClass(AlbionBubble.class, new AABB(p.blockPosition()).inflate(SPACING)).isEmpty()) return;
        if (AlbionBubble.open(p, DURATION * (digger ? 2 : 1)) != null)
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.albion_surfaces").withStyle(ChatFormatting.GOLD));
    }
}
