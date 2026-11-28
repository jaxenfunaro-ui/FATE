package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * Devour (喰らう), Consumption. An Origin of Consumption takes in what it touches: a cone of
 * hunger {@value #RANGE} blocks deep strikes up to {@value #MAX_TARGETS} living things for
 * {@code 3 + 1.5 × Mystery}, and the caster takes back half of the damage dealt as health and
 * twice it as Od.
 */
public final class Devour extends SignatureCraft {
    public static final double RANGE = 6;
    public static final int MAX_TARGETS = 5;

    public Devour() {
        super(null, Origin.CONSUMPTION, 25f, 25f, Target.AIMED);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        float per = 3f + 1.5f * mystery;
        float dealt = 0;
        List<LivingEntity> targets = cone(caster, RANGE, 35);
        for (LivingEntity e : targets.subList(0, Math.min(MAX_TARGETS, targets.size()))) {
            float before = e.getHealth();
            e.damageCooldownTime = 0;
            e.hurtServer(level, level.damageSources().indirectMagic(caster, caster), per);
            dealt += Math.max(0, before - e.getHealth());
            MagicFx.stream(level, MagicFx.mote(0x6A1A8A), e.getBoundingBox().getCenter(), caster.getEyePosition().subtract(0, 0.4, 0), 3);
        }
        caster.heal(dealt * 0.5f);
        data.setOd(data.od() + dealt * 2f);
        level.playSound(null, caster, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.5f, 1.6f);
        MagicFx.curse(level, caster.getEyePosition().add(caster.getViewVector(1f).scale(2)), 14, 0.6, 0.02);
    }
}
