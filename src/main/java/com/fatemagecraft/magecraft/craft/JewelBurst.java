package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The bare Jewel craft: the stored prana is released all at once as an elemental blast. This is
 * what an uninscribed gem does when broken, Rin's go-to "throw the gem and detonate it".
 *
 * <pre>
 * radius = 2.5 + √prana / 4      (Quartz ≈ 4.3, Diamond ≈ 10.4)
 * damage = prana × 0.12, linear falloff to 35% at the edge
 * </pre>
 */
public final class JewelBurst extends Magecraft {
    private static final float DAMAGE_PER_PRANA = 0.12f;

    public JewelBurst() {
        super(null, 10f, Target.AIMED);
    }

    public static float radius(float prana) {
        return 2.5f + Mth.sqrt(prana) / 4f;
    }

    @Override
    public void discharge(JewelContext ctx) {
        ServerLevel level = ctx.level();
        Vec3 c = ctx.center();
        float radius = radius(ctx.prana());
        float baseDamage = ctx.prana() * DAMAGE_PER_PRANA;
        Element element = ctx.element();
        DamageSource source = level.damageSources().indirectMagic(ctx.caster(), ctx.caster());

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius),
                e -> e != ctx.caster() && e.isAlive())) {
            double dist = target.position().add(0, target.getBbHeight() / 2, 0).distanceTo(c);
            if (dist > radius) continue;
            float falloff = (float) Mth.lerp(dist / radius, 1.0, 0.35);
            float damage = baseDamage * falloff * (element == Element.ETHER ? 1.15f : 1f);
            target.hurtServer(level, source, damage);
            applyElement(target, element, c, falloff);
        }

        int color = element == null ? 0xF0F0FF : element.color();
        int count = Mth.clamp((int) (ctx.prana() / 4), 20, 300);
        level.sendParticles(new DustParticleOptions(color, 1.6f), c.x, c.y, c.z, count, radius / 3, radius / 3, radius / 3, 0.05);
        level.sendParticles(ctx.prana() >= 300 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        if (element == Element.FIRE) level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, count / 2, radius / 3, radius / 4, radius / 3, 0.08);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS,
                Mth.clamp(ctx.prana() / 200f, 1f, 4f), 1.2f);
    }

    private static void applyElement(LivingEntity target, Element element, Vec3 c, float strength) {
        if (element == null) return;
        Vec3 away = target.position().subtract(c).normalize();
        switch (element) {
            case FIRE -> target.igniteForTicks((int) (100 * strength));
            case WATER -> {
                target.clearFire();
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) (120 * strength), 1));
            }
            case EARTH -> target.push(0, 0.7 * strength, 0);
            case WIND -> target.push(away.x * 1.8 * strength, 0.35 * strength, away.z * 1.8 * strength);
            case ETHER -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) (160 * strength), 0));
            default -> {}
        }
        target.needsSync = true;
    }
}
