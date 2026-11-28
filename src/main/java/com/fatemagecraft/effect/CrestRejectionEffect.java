package com.fatemagecraft.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Crest Rejection: the body fighting a grafted Magic Crest like a foreign organ (TYPE-MOON wiki:
 * "even an accustomed magus can catch a fever from the Magic Crest's foreign presence"). A fever
 * that burns food, and (in CircuitController) slows Od regeneration while it lasts.
 */
public class CrestRejectionEffect extends MobEffect {
    public CrestRejectionEffect() {
        super(MobEffectCategory.HARMFUL, 0x3BE8A0);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        return tickCount % 40 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        if (mob instanceof Player p) p.causeFoodExhaustion(0.4f * (amplification + 1));
        return true;
    }
}
