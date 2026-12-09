package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Stillness (静止), Stagnation. Araya Souren's Origin: "to stop", to hold things in place. Within
 * {@code 4 + Mystery} blocks every living thing but the caster is held (Slowness V and Mining
 * Fatigue, motion cancelled) for {@code 2 + Mystery} seconds, and projectiles in flight stop dead.
 */
public final class Stillness extends SignatureCraft {
    public Stillness() {
        super(null, Origin.STAGNATION, 30f, 25f, Target.SELF);
    }

    public static double radius(float mystery) { return 4 + mystery; }

    /** Holds {@code e} in place for {@code ticks}: Slowness V and Mining Fatigue, motion cancelled. */
    public static void hold(LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 4, false, false, true));
        e.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, ticks, 2, false, false, true));
        e.setDeltaMovement(Vec3.ZERO);
        e.needsSync = true;
        e.syncVelocity = true;   // needsSync reaches only other clients; a player moves itself
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        double r = radius(mystery);
        int ticks = (int) ((2 + mystery) * 20);
        Vec3 c = caster.position();
        for (LivingEntity e : around(caster, c, r)) hold(e, ticks);
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(r))) {
            if (p.getOwner() == caster) continue;
            p.setDeltaMovement(Vec3.ZERO);
            p.needsSync = true;
        }
        level.playSound(null, caster, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 0.5f);
        MagicFx.shockwave(level, c.add(0, 0.1, 0), (float) r, 0x8FA8C8);
    }
}
