package com.fatemagecraft.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Soil of Genesis (創世の土, TYPE-MOON wiki "Nrvnqsr Chaos"): a "cage" of chaos from the Age of
 * Gods that pins its victim to the ground and grows into "formless mud that begins to completely
 * swallow her form". Held fast, and crushed harder each second; the amplifier is how many lives of
 * chaos went into it, in hundreds. Damage numbers are a gap-fill.
 */
public class SoilOfGenesisEffect extends MobEffect {
    public SoilOfGenesisEffect() {
        super(MobEffectCategory.HARMFUL, 0x120E18);
        addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(com.fatemagecraft.FateMagecraft.MOD_ID, "effect.soil_of_genesis"),
                -1.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(com.fatemagecraft.FateMagecraft.MOD_ID, "effect.soil_of_genesis_jump"),
                -1.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
        mob.syncVelocity = true;
        if (mob.tickCount % 20 == 0) {
            mob.hurtServer(level, level.damageSources().magic(), 1f + amplification);
            com.fatemagecraft.vfx.MagicFx.curse(level, mob.position().add(0, 0.3, 0), 10, 0.5, 0.01);
        }
        return true;
    }
}
