package com.fatemagecraft.grail;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * The black mud's curse (All the World's Evils, {@link BlackMudBlock}): the world's evils gnaw at whom it touched.
 * Gap-fill: one point of the mud's harm every two seconds while it lasts.
 */
public class AllTheWorldsEvilsEffect extends MobEffect {
    public AllTheWorldsEvilsEffect() { super(MobEffectCategory.HARMFUL, BlackMudBlock.EVIL_RED); }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) { return tickCount % 40 == 0; }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        mob.hurtServer(level, BlackMudBlock.source(level), 1f + amplification);
        return true;
    }
}
