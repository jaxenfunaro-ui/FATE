package com.fatemagecraft.effect;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Excarnation Rite (鳥葬式典): "countless crows ... descend upon the target" of the Black Key and
 * pick it apart, twice a second.
 */
public class ExcarnationEffect extends MobEffect {
    public static final float PECK = 1.5f;

    public ExcarnationEffect() {
        super(MobEffectCategory.HARMFUL, 0x2A2430);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        return tickCount % 10 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        mob.hurtServer(level, level.damageSources().magic(), PECK);
        // shortcut: black feathers stand in for the crows until they are modelled (Phase 10 step 8).
        MagicFx.shards(level, mob.getEyePosition(), 6, 0.15, 0x2A2430);
        return true;
    }
}
