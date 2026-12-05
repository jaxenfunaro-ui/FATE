package com.fatemagecraft.emiya;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Innate Time Control (固有時制御), the Emiya family's Time Manipulation shrunk to Kiritsugu's body.
 * TYPE-MOON wiki ("Time Manipulation", "Kiritsugu Emiya"): a Bounded Field "that can be regarded as
 * a type of Reality Marble", kept inside the body so it needs no ritual; it can only accelerate or
 * stagnate, never reverse. Chant "Time alter" and the degree; "Release alter" ends it.
 *
 * <ul>
 *   <li><b>Double Accel</b>: blood flow, metabolism and muscle sped up together; the magus moves
 *       and strikes twice as fast. <b>Triple</b> and <b>Square Accel</b> go three and four times as
 *       fast; canon: without Avalon "Double Accel is his limit".</li>
 *   <li><b>Triple Stagnate</b>: the body at a third of its speed. Heartbeat and breath so faint that
 *       Volumen could not pick them out, so nothing beyond {@value #STAGNATE_SENSE} blocks can find
 *       the magus; the corneas take in three times the light (Night Vision); breath lasts three times
 *       as long; the body is slowed.</li>
 *   <li>When the field drops (it runs out, or the same craft is chanted again: Release alter) the
 *       World's own adjustment corrects the "incorrect time" inside the flesh: burst vessels and
 *       fractured limbs after accel, burst capillaries after stagnate. Damage per second altered:
 *       {@link #backlashPerSecond}. Avalon sealed in the body keeps it from killing (see {@link Avalon}).</li>
 * </ul>
 * Gap-fills: every number (durations, costs, damage, the sense distance), release by re-chanting,
 * and that Triple and Square Accel can be forced without Avalon at a deadly price.
 */
public final class TimeAlter extends SignatureCraft {
    public static final int GOLD = 0xE8C46A, STAGNATE_BLUE = 0x8FB8D8;
    public static final double STAGNATE_SENSE = 4;
    private static final String KEY = "fatemagecraft:time_alter";
    public static final ResourceKey<DamageType> WORLD_CORRECTION =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "world_correction"));

    /** 2, 3 or 4 times as fast; 0 for Triple Stagnate. */
    private final int accel;

    public TimeAlter(int accel, float cost) {
        super(null, null, cost, cost, Target.SELF);
        this.accel = accel;
    }

    public int accel() { return accel; }
    public boolean stagnate() { return accel == 0; }

    /** Release alter costs nothing. */
    @Override
    public float castCost(CastContext.Preview preview) {
        return altered(preview.caster()) ? 0f : super.castCost(preview);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        if (altered(caster)) { release(caster); return; }
        alter(caster, accel, mystery);
        caster.sendOverlayMessage(Component.translatable("message.fatemagecraft.time_alter", displayName())
                .withStyle(ChatFormatting.GOLD));
    }

    // ---- the field in the body ------------------------------------------------------------------

    /** Raises the field: {@code accel} 2..4, or 0 to stagnate. Accel lasts 3 s × mystery, stagnate 10 s. */
    public static void alter(LivingEntity e, int accel, float mystery) {
        release(e);
        int ticks = Math.max(20, Math.round((accel == 0 ? 200 : 60) * mystery));
        e.getPersistentData().putLong(KEY, e.level().getGameTime());
        if (accel == 0) {
            e.addEffect(new MobEffectInstance(ModEffects.TIME_STAGNATE, ticks, 0, false, false, true));
            e.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks, 0, false, false, false));
        } else {
            e.addEffect(new MobEffectInstance(ModEffects.TIME_ACCEL, ticks, accel - 2, false, false, true));
        }
        if (e.level() instanceof ServerLevel sl) {
            MagicFx.glyphs(sl, e.position().add(0, e.getBbHeight() * 0.5, 0), 14, 0.5, accel == 0 ? STAGNATE_BLUE : GOLD);
            sl.playSound(null, e, accel == 0 ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, accel == 0 ? 0.6f : 1.8f);
        }
    }

    public static boolean altered(LivingEntity e) {
        return e.hasEffect(ModEffects.TIME_ACCEL) || e.hasEffect(ModEffects.TIME_STAGNATE);
    }

    /** A stagnated body's heartbeat and breath are lost in the world's noise beyond a few blocks. */
    public static boolean unsensed(LivingEntity seeker, LivingEntity target) {
        return target.hasEffect(ModEffects.TIME_STAGNATE) && seeker.distanceTo(target) > STAGNATE_SENSE;
    }

    /** 2..4 while accelerated, else 1. */
    public static int speed(LivingEntity e) {
        MobEffectInstance fx = e.getEffect(ModEffects.TIME_ACCEL);
        return fx == null ? 1 : fx.getAmplifier() + 2;
    }

    /** Release alter: ends the field now (the backlash follows from the effect's removal). */
    public static void release(LivingEntity e) {
        e.removeEffect(ModEffects.TIME_ACCEL);
        if (e.hasEffect(ModEffects.TIME_STAGNATE)) {
            e.removeEffect(ModEffects.TIME_STAGNATE);
            e.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** The World's correction per second spent altered: 1.5 / 4 / 8 after accel, 0.5 after stagnate. */
    public static float backlashPerSecond(int accel) {
        return switch (accel) { case 0 -> 0.5f; case 2 -> 1.5f; case 3 -> 4f; default -> 8f; };
    }

    /** "The world's own adjustment" forcibly corrects the incorrect time inside the body. */
    static void correct(LivingEntity e, int accel, float seconds) {
        if (!(e.level() instanceof ServerLevel sl) || !e.isAlive()) return;
        float damage = backlashPerSecond(accel) * seconds;
        DamageSource src = new DamageSource(sl.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(WORLD_CORRECTION));
        if (Avalon.sealed(e)) damage = Avalon.mend(e, damage);   // healed seconds before it kills
        e.damageCooldownTime = 0;
        e.hurtServer(sl, src, damage);
        int pain = Math.round(20 * seconds) * Math.max(1, accel - 1);
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, pain, accel >= 3 ? 1 : 0, false, false, true));
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, pain, 0, false, false, true));
        MagicFx.shards(sl, e.position().add(0, e.getBbHeight() * 0.6, 0), 10 + 6 * accel, 0.15, 0x9A1C22);
        sl.playSound(null, e, SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS, 1f, 0.6f);
        if (e instanceof ServerPlayer p)
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.world_correction").withStyle(ChatFormatting.DARK_RED));
    }

    // ---- effects --------------------------------------------------------------------------------

    /** Accelerated: speed and swing ×(amplifier + 2); afterimages in gold. */
    public static final class Accel extends MobEffect {
        public Accel() {
            super(MobEffectCategory.BENEFICIAL, GOLD);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "effect.time_accel"),
                    1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            addAttributeModifier(Attributes.ATTACK_SPEED, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "effect.time_accel_swing"),
                    1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override public boolean shouldApplyEffectTickThisTick(int tick, int amp) { return tick % 2 == 0; }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity e, int amp) {
            MagicFx.motes(level, e.position().add(0, e.getBbHeight() * 0.5, 0), 2 + amp, 0.3, 0.0, GOLD);
            return true;
        }
    }

    /** Stagnated: slowed; breath lasts three times as long; unheard beyond a few blocks. */
    public static final class Stagnate extends MobEffect {
        public Stagnate() {
            super(MobEffectCategory.NEUTRAL, STAGNATE_BLUE);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "effect.time_stagnate"),
                    -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override public boolean shouldApplyEffectTickThisTick(int tick, int amp) { return true; }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity e, int amp) {
            if (e.tickCount % 3 != 0 && e.getAirSupply() < e.getMaxAirSupply()) e.setAirSupply(e.getAirSupply() + 1);
            if (e.tickCount % 10 == 0) {
                for (Mob m : level.getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(32), m -> m.getTarget() == e))
                    if (unsensed(m, e)) m.setTarget(null);
            }
            return true;
        }
    }

    // ---- events ---------------------------------------------------------------------------------

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onRemove(MobEffectEvent.Remove event) { ended(event.getEntity(), event.getEffectInstance()); }

        @SubscribeEvent
        public static void onExpire(MobEffectEvent.Expired event) { ended(event.getEntity(), event.getEffectInstance()); }

        /** Corrections wait for the end of the tick: effects may be mid-iteration when one ends. */
        private static final java.util.List<Runnable> PENDING = new java.util.ArrayList<>();

        private static void ended(LivingEntity e, MobEffectInstance fx) {
            if (fx == null || e.level().isClientSide()) return;
            int accel = fx.is(ModEffects.TIME_ACCEL) ? fx.getAmplifier() + 2 : fx.is(ModEffects.TIME_STAGNATE) ? 0 : -1;
            if (accel < 0) return;
            long now = e.level().getGameTime();
            float seconds = Math.max(1, now - e.getPersistentData().getLongOr(KEY, now)) / 20f;
            e.getPersistentData().remove(KEY);
            PENDING.add(() -> correct(e, accel, seconds));
        }

        @SubscribeEvent
        public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) { flush(); }

        /** Applies waiting corrections now; also for tests. */
        public static void flush() {
            if (PENDING.isEmpty()) return;
            var now = new java.util.ArrayList<>(PENDING);
            PENDING.clear();
            now.forEach(Runnable::run);
        }

        /** A stagnated body cannot be picked out from the world's noise beyond a few blocks. */
        @SubscribeEvent
        public static void onChangeTarget(LivingChangeTargetEvent event) {
            LivingEntity t = event.getNewAboutToBeSetTarget();
            if (t != null && unsensed(event.getEntity(), t)) event.setCanceled(true);
        }
    }

    /** Every Time Alter craft; studying one teaches the whole of Innate Time Control. */
    public static java.util.List<Magecraft> all() {
        return java.util.List.of(ModMagecraft.DOUBLE_ACCEL.get(), ModMagecraft.TRIPLE_ACCEL.get(),
                ModMagecraft.SQUARE_ACCEL.get(), ModMagecraft.TRIPLE_STAGNATE.get());
    }
}
