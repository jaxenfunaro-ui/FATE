package com.fatemagecraft.effect;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Bound by the Shroud of Magdalene: the cloth holds the man fast, so he cannot move. It does no harm. */
public class ShroudBoundEffect extends MobEffect {
    public ShroudBoundEffect() {
        super(MobEffectCategory.HARMFUL, 0xB0142A);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, Identifier.fromNamespaceAndPath("fatemagecraft", "effect.shroud_bound"),
                -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.JUMP_STRENGTH, Identifier.fromNamespaceAndPath("fatemagecraft", "effect.shroud_bound_jump"),
                -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) { return true; }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        Vec3 v = mob.getDeltaMovement();
        mob.setDeltaMovement(0, Math.min(v.y, 0), 0);
        mob.needsSync = true;
        mob.syncVelocity = true;
        return true;
    }
}
