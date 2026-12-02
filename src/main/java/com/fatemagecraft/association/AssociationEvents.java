package com.fatemagecraft.association;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Completes the Pride ceremony's rebirth when its time comes, and keeps the Carillon Observatory's watch. */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class AssociationEvents {
    private AssociationEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.tickCount % 10 == 0) Promotion.tick(p);
        SealingDesignation.tick(p);
        Campus.tick(p);
        Albion.tick(p);
    }
}
