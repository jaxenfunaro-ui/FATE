package com.fatemagecraft.event;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.magus.circuit.CircuitController;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Awakened Origins' passive traits, and the Severed and Taboo effects.
 *
 * <table>
 *   <tr><td>Sword</td><td>Tracing (in Projection).</td></tr>
 *   <tr><td>Severing and Binding</td><td>A wound of {@value #KNIT_MIN_DAMAGE}+ knits itself: Regeneration I
 *       for 4 s, at most every {@value #KNIT_COOLDOWN_TICKS} ticks.</td></tr>
 *   <tr><td>Consumption</td><td>Melee hits feed the caster Od equal to the damage dealt.</td></tr>
 *   <tr><td>Stagnation</td><td>Standing still for 2 s grants Resistance I.</td></tr>
 *   <tr><td>Nothingness</td><td>A {@value #NOTHING_CHANCE} chance that magic damage finds nothing to hit.</td></tr>
 *   <tr><td>Prohibition</td><td>Grimoires are deciphered 25% faster (forbidden knowledge).</td></tr>
 * </table>
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class OriginEvents {
    private OriginEvents() {}

    public static final float KNIT_MIN_DAMAGE = 4f;
    public static final int KNIT_COOLDOWN_TICKS = 400;
    public static final float NOTHING_CHANCE = 0.25f;

    private static final Map<UUID, Long> LAST_KNIT = new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3> LAST_POS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> STILL_SECONDS = new ConcurrentHashMap<>();

    private static Origin origin(LivingEntity e) {
        return e instanceof ServerPlayer p ? ModAttachments.get(p).origin() : Origin.UNAWAKENED;
    }

    public static boolean isMagic(DamageSource source) {
        return source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC);
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        // Taboo: the bearer is forbidden to harm anyone.
        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker.hasEffect(ModEffects.TABOO)) {
            event.setCanceled(true);
            return;
        }
        if (origin(victim) == Origin.NOTHINGNESS && isMagic(event.getSource())
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && victim.getRandom().nextFloat() < NOTHING_CHANCE) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (event.getEntity().hasEffect(ModEffects.SEVERED)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        if (origin(victim) == Origin.SEVERING_AND_BINDING && event.getInflictedDamage() >= KNIT_MIN_DAMAGE && victim.isAlive()) {
            long now = victim.level().getGameTime();
            Long last = LAST_KNIT.get(victim.getUUID());
            if (last == null || now - last >= KNIT_COOLDOWN_TICKS) {
                LAST_KNIT.put(victim.getUUID(), now);
                victim.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, false, false, true));
            }
        }
        DamageSource src = event.getSource();
        if (src.getEntity() instanceof ServerPlayer attacker && com.fatemagecraft.util.Damage.isMelee(src)
                && origin(attacker) == Origin.CONSUMPTION) {
            MagusData d = ModAttachments.get(attacker);
            d.setOd(d.od() + event.getInflictedDamage());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        MagusData d = ModAttachments.get(p);
        if (p.hasEffect(ModEffects.TABOO)) {
            if (d.isChanting()) AriaChant.cancel(p, d, "message.fatemagecraft.taboo_forbids");
            if (d.circuitsActive()) CircuitController.setActive(p, d, false);
        }
        if (d.origin() == Origin.STAGNATION) {
            Vec3 last = LAST_POS.put(p.getUUID(), p.position());
            int still = last != null && last.distanceToSqr(p.position()) < 0.01 ? STILL_SECONDS.merge(p.getUUID(), 1, Integer::sum) : 0;
            if (still == 0) STILL_SECONDS.put(p.getUUID(), 0);
            if (still >= 2) p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 30, 0, true, false, true));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST_KNIT.remove(id);
        LAST_POS.remove(id);
        STILL_SECONDS.remove(id);
    }
}
