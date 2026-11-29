package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * A protective ward unfolded from a gem around the caster and nearby allies. Absorption
 * scales with the stored prana, and Earth-resonant stones give a longer Resistance.
 */
public final class JewelBarrier extends Magecraft {
    private static final double RADIUS = 5.0;

    public JewelBarrier() {
        super(Element.EARTH, 20f, Target.SELF);
    }

    @Override
    public void discharge(JewelContext ctx) {
        int absorption = Mth.clamp((int) (ctx.prana() / 80f), 0, 9);
        int duration = Mth.clamp((int) (ctx.prana() * 1.5f), 200, 2400);
        if (ctx.element() == Element.EARTH) duration = (int) (duration * 1.5f);
        for (ServerPlayer ally : ctx.level().getEntitiesOfClass(ServerPlayer.class, ctx.caster().getBoundingBox().inflate(RADIUS))) {
            ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, duration, absorption, false, false, true));
            ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, duration, ctx.prana() >= 400 ? 1 : 0, false, false, true));
        }
        var c = ctx.center();
        MagicFx.shockwave(ctx.level(), ctx.caster().position().add(0, 0.05, 0), (float) RADIUS, 0xE8D27A);
        MagicFx.motes(ctx.level(), c, 40, RADIUS / 3, 0.03, 0xE8D27A);
        MagicFx.glyphs(ctx.level(), c, 10, RADIUS / 3, 0xE8D27A);
        ctx.level().playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 1.4f);
    }
}
