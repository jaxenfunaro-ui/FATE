package com.fatemagecraft.event;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.mysticcode.VolumenHydrargyrumItem;
import com.fatemagecraft.registry.ModEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class MysticCodeEvents {
    private MysticCodeEvents() {}

    // ---- Volumen Hydrargyrum: auto-guard ----

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && VolumenHydrargyrumItem.tryGuard(player, event.getSource(), event.getAmount())) {
            event.setCanceled(true);
        }
    }

    /** Projectiles are swatted aside rather than passing through the player. */
    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer player)) return;
        if (event.getProjectile().getOwner() == player) return;
        if (VolumenHydrargyrumItem.findGuard(player) == null) return;
        var source = player.level().damageSources().mobProjectile(event.getProjectile(), null);
        if (VolumenHydrargyrumItem.tryGuard(player, source, 2.0f)) {
            event.setCanceled(true);
            event.getProjectile().discard();
        }
    }

    // ---- Black Keys: shadow pinning ----

    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        if (isPinned(event.getEntityLiving())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPearl(EntityTeleportEvent.EnderPearl event) {
        if (isPinned(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onChorus(EntityTeleportEvent.ItemConsumption event) {
        if (event.getEntity() instanceof LivingEntity l && isPinned(l)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity e = event.getEntity();
        if (isPinned(e)) {
            e.setDeltaMovement(0, 0, 0);
            e.needsSync = true;
        }
    }

    private static boolean isPinned(LivingEntity e) {
        return e.hasEffect(ModEffects.SHADOW_PINNED);
    }
}
