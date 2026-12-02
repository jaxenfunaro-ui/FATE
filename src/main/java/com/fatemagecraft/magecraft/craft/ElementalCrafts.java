package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * One signature chanted craft per elemental alignment (属性). Magi learn their own element's craft
 * on awakening; anyone can learn the others from grimoires, paying full price for them (an element
 * match takes 30% off, see {@link com.fatemagecraft.magus.energy.PranaService}).
 */
public final class ElementalCrafts {
    private ElementalCrafts() {}

    /** Fire: a lance of flame that pierces up to three targets along {@value #RANGE} blocks. */
    public static final class FlameLance extends SignatureCraft {
        public static final double RANGE = 24;

        public FlameLance() { super(Element.FIRE, null, 20f, 20f, Target.AIMED); }

        public static float damage(float mystery) { return 4f + 2f * mystery; }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            Vec3 eye = caster.getEyePosition();
            Vec3 end = aimEnd(caster, RANGE);
            List<LivingEntity> hit = new ArrayList<>();
            Vec3 from = eye;
            for (int i = 0; i < 3; i++) {
                List<LivingEntity> skip = List.copyOf(hit);
                EntityHitResult r = ProjectileUtil.getEntityHitResult(level, caster, from, end, new AABB(from, end).inflate(1),
                        e -> e instanceof LivingEntity l && l.isAlive() && !skip.contains(l), 0.4f);
                if (r == null || !(r.getEntity() instanceof LivingEntity l)) break;
                hit.add(l);
                from = r.getLocation();
            }
            for (LivingEntity e : hit) {
                e.damageCooldownTime = 0;
                e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), damage(mystery));
                e.igniteForSeconds(3 + mystery);
            }
            level.playSound(null, caster, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 0.8f);
            MagicFx.beam(caster, end, 6, 0xFF7A2C, 0.45f);
            MagicFx.stream(level, com.fatemagecraft.registry.ModParticles.FLAME_WISP.get(), eye.add(caster.getViewVector(1f)), end, 2);
        }
    }

    /** Water: a torrent that throws back, soaks and slows everything in a cone; puts out the caster. */
    public static final class Torrent extends SignatureCraft {
        public static final double RANGE = 8;

        public Torrent() { super(Element.WATER, null, 18f, 18f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            for (LivingEntity e : cone(caster, RANGE, 40)) {
                e.damageCooldownTime = 0;
                e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), 2f + mystery);
                e.clearFire();
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, false, true));
                shove(e, caster.position(), 1.2 + 0.3 * mystery, 0.35);
            }
            caster.clearFire();
            caster.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 600, 0, false, false, true));
            level.playSound(null, caster, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.2f, 0.9f);
            Vec3 eye = caster.getEyePosition();
            MagicFx.stream(level, com.fatemagecraft.registry.ModParticles.WATER_DROP.get(), eye, eye.add(caster.getViewVector(1f).scale(RANGE)), 4);
            MagicFx.motes(level, eye.add(caster.getViewVector(1f).scale(3)), 20, 1.2, 0.05, Element.WATER.color());
        }
    }

    /** Earth: the ground seizes everything around the caster, and the caster stands firm. */
    public static final class EarthenBind extends SignatureCraft {
        public EarthenBind() { super(Element.EARTH, null, 18f, 18f, Target.SELF); }

        public static double radius(float mystery) { return 5 + mystery; }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            double r = radius(mystery);
            int ticks = (int) (60 + 40 * mystery);
            for (LivingEntity e : around(caster, caster.position(), r)) {
                e.damageCooldownTime = 0;
                e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), 2f);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 2, false, false, true));
                e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
                e.needsSync = true;
                e.syncVelocity = true;   // needsSync reaches only other clients; a player moves itself
                MagicFx.shards(level, e.position().add(0, 0.2, 0), 6, 0.15, Element.EARTH.color());
            }
            caster.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, (int) (100 + 60 * mystery), 0, false, false, true));
            level.playSound(null, caster, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
            MagicFx.shockwave(level, caster.position().add(0, 0.1, 0), (float) r, Element.EARTH.color());
        }
    }

    /** Wind: the caster rides a gust forward, scattering whatever stands close by. */
    public static final class GaleStep extends SignatureCraft {
        public GaleStep() { super(Element.WIND, null, 12f, 12f, Target.SELF); }

        public static double speed(float mystery) { return 1.6 + 0.3 * mystery; }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            for (LivingEntity e : around(caster, caster.position(), 3)) shove(e, caster.position(), 0.9, 0.3);
            Vec3 look = caster.getViewVector(1f);
            caster.setDeltaMovement(look.x * speed(mystery), Math.max(0.35, look.y * speed(mystery)), look.z * speed(mystery));
            caster.connection.send(new ClientboundSetEntityMotionPacket(caster));
            caster.resetFallDistance();
            caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true));
            level.playSound(null, caster, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1f, 1.1f);
            MagicFx.motes(level, caster.position().add(0, 0.5, 0), 24, 0.6, 0.12, Element.WIND.color());
        }
    }

    /** Ether: a lantern of spirit light that shows every living thing within {@value #RANGE} blocks. */
    public static final class SpiritLantern extends SignatureCraft {
        public static final double RANGE = 32;

        public SpiritLantern() { super(Element.ETHER, null, 10f, 12f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int ticks = (int) (200 + 100 * mystery);
            for (LivingEntity e : around(caster, caster.position(), RANGE))
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false, true));
            caster.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks * 2, 0, false, false, true));
            level.playSound(null, caster, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.6f);
            MagicFx.shockwave(level, caster.position().add(0, 0.1, 0), 12f, Element.ETHER.color());
            MagicFx.glyphs(level, caster.position().add(0, 1.6, 0), 12, 0.6, Element.ETHER.color());
        }
    }

    /**
     * Hollow (Imaginary Numbers): Sakura's shadow. A shade rises under the target and binds it:
     * {@code 3 + Mystery} damage, then Slowness IV, Blindness and Wither for {@code 3 + 2 × Mystery} s.
     */
    public static final class ImaginaryShadow extends SignatureCraft {
        public static final double RANGE = 20;

        public ImaginaryShadow() { super(Element.HOLLOW, null, 25f, 25f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            LivingEntity target = aimed(caster, RANGE);
            if (target == null) return;
            int ticks = (int) ((3 + 2 * mystery) * 20);
            target.damageCooldownTime = 0;
            target.hurtServer(level, level.damageSources().indirectMagic(caster, caster), 3f + mystery);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 3, false, false, true));
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false, true));
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, ticks, 0, false, false, true));
            level.playSound(null, target, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.6f, 0.5f);
            MagicFx.curse(level, target.position().add(0, 0.3, 0), 30, 0.5, 0.03);
            MagicFx.shockwave(level, target.position().add(0, 0.05, 0), 1.8f, 0x2A1E3A);
        }
    }
}
