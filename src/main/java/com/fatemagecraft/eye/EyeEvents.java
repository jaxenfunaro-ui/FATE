package com.fatemagecraft.eye;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.util.Aim;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Mystic Eye behaviour that lives in events: Precognition dodging, Jinx's missed blows, Death
 * Perception cutting along the lines, and mobs that cannot turn on the one who beguiled them.
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class EyeEvents {
    private EyeEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            EyeService.tick(p);
            EyeRitual.tick(p);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        EyeService.forget(event.getEntity());
        EyeRitual.cancel(event.getEntity());
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        DamageSource src = event.getSource();
        // Death Perception sees the lines of a barrier isolated from space: a blow struck across it cuts it down.
        if (src.getDirectEntity() instanceof Player p && com.fatemagecraft.util.Damage.isMelee(src)
                && EyeService.open(p) == MysticEyeType.DEATH_PERCEPTION)
            com.fatemagecraft.field.Isolation.cut(level, p, p.position(), victim.position());
        // Jinx: misfortune makes the bearer's blows go astray.
        if (src.getEntity() instanceof LivingEntity attacker && attacker.hasEffect(ModEffects.MISFORTUNE)
                && attacker.getRandom().nextFloat() < EyeService.JINX_MISS) {
            event.setCanceled(true);
            return;
        }
        // Precognition: the blow was seen before it came.
        if (victim instanceof Player p && EyeService.open(p) == MysticEyeType.PRECOGNITION && src.getEntity() != null
                && p.getRandom().nextFloat() < EyeService.PRECOG_DODGE) {
            // gap-fill: a violet shimmer where the blow would have landed
            com.fatemagecraft.vfx.MagicFx.motes(level, p.position().add(0, 1, 0), 6, 0.35, 0.02, 0x9A6CFF);
            com.fatemagecraft.vfx.MagicFx.sparks(level, p.position().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0x9A6CFF);
            event.setCanceled(true);
            return;
        }
        // Death Perception: a melee blow along the lines of death, armour or not.
        if (src.getDirectEntity() instanceof Player p && com.fatemagecraft.util.Damage.isMelee(src)
                && EyeService.open(p) == MysticEyeType.DEATH_PERCEPTION && Aim.trace(p, EyeService.RANGE).entity() == victim) {
            event.setAmount(event.getAmount() * 3f);
            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0f);
            // the point of death, where the blow went in: only Shiki sees it
            if (p instanceof net.minecraft.server.level.ServerPlayer sp)
                com.fatemagecraft.vfx.MagicFx.eyeFor(sp, com.fatemagecraft.network.VfxPayload.Kind.DEATH_POINT, victim.getId(),
                        Aim.trace(p, EyeService.RANGE).location(), 0x0A0A18, 0, 14);
        }
    }

    /** Beguiled, compelled and enthralled mobs cannot set their sights on a player. */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getNewAboutToBeSetTarget() instanceof Player && event.getEntity().hasEffect(ModEffects.BEGUILED))
            event.setCanceled(true);
    }

    /** Death Perception: the block you look at falls apart along its lines. */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player p = event.getEntity();
        if (EyeService.open(p) != MysticEyeType.DEATH_PERCEPTION) return;
        if (event.getState().getDestroySpeed(p.level(), event.getPosition().orElse(p.blockPosition())) >= 0)
            event.setNewSpeed(1000f);
    }
}
