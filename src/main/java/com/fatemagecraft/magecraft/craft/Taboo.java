package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/**
 * Taboo (禁忌), Prohibition. The caster forbids the target to act against anyone: for
 * {@code 5 + 3 × Mystery} seconds the target's attacks do nothing and a magus among them cannot
 * open their circuits or chant (see {@code OriginEvents}).
 */
public final class Taboo extends SignatureCraft {
    public static final double RANGE = 24;

    public Taboo() {
        super(null, Origin.PROHIBITION, 30f, 25f, Target.AIMED);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        LivingEntity target = aimed(caster, RANGE);
        if (target == null) return;
        target.addEffect(new MobEffectInstance(ModEffects.TABOO, (int) ((5 + 3 * mystery) * 20), 0, false, false, true));
        level.playSound(null, target, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1f, 0.6f);
        MagicFx.glyphs(level, target.getBoundingBox().getCenter(), 14, 0.5, 0x5A2A8A);
        MagicFx.beam(caster, target.getBoundingBox().getCenter(), 6, 0x5A2A8A, 0.15f);
    }
}
