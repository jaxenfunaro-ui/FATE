package com.fatemagecraft.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Shadow Pinned (影縫い): a Black Key driven through the target's shadow nails its existence in
 * place. Each tick, horizontal motion is cancelled (the target can still fall). Teleports and jumps
 * are cancelled in {@code MysticCodeEvents}.
 */
public class ShadowPinnedEffect extends MobEffect {
    public ShadowPinnedEffect() {
        super(MobEffectCategory.HARMFUL, 0x1B1426);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        Vec3 v = mob.getDeltaMovement();
        mob.setDeltaMovement(0, Math.min(v.y, 0), 0);
        mob.needsSync = true;
        return true;
    }
}
