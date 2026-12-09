package com.fatemagecraft.mysticcode;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Fragarach's answer and the Shroud of Martin's seal. */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class CodeEvents {
    private CodeEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().getEntity() instanceof LivingEntity attacker
                && FragarachItem.answer(p, attacker, event.getAmount()))
            event.setCanceled(true);
        else if (event.getEntity() instanceof ServerPlayer p && BronzeLinkItem.deflect(p, event.getSource(), event.getAmount()))
            event.setCanceled(true);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        HolyShroudItem.martinTick(p);
        if (p.tickCount % 10 == 0 && FragarachItem.primedIn(p) != null) {   // the ball floating behind its user
            Vec3 back = p.position().add(p.getLookAngle().multiply(-0.8, 0, -0.8)).add(0, 1.9, 0);
            MagicFx.motes(p.level(), back, 2, 0.05, 0.0, 0x9A9A9A);
        }
    }
}
