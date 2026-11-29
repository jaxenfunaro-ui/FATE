package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Restorative release. Rin spent her father's most precious jewel, holding decades of the
 * Tohsaka family's prana, to pull Shirou back from death. A large enough stone can do the same
 * here: at 1000 prana it fully restores a player.
 */
public final class JewelHealing extends Magecraft {
    private static final double RADIUS = 4.0;

    public JewelHealing() {
        super(Element.WATER, 25f, Target.SELF);
    }

    @Override
    public void discharge(JewelContext ctx) {
        float heal = ctx.prana() * 0.08f * (ctx.element() == Element.WATER ? 1.25f : 1f);
        for (ServerPlayer ally : ctx.level().getEntitiesOfClass(ServerPlayer.class, ctx.caster().getBoundingBox().inflate(RADIUS))) {
            ally.heal(heal);
            ally.removeEffect(MobEffects.POISON);
            ally.removeEffect(MobEffects.WITHER);
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100 + (int) ctx.prana() / 4, 0, false, false, true));
        }
        var c = ctx.center();
        MagicFx.motes(ctx.level(), c, 40, RADIUS / 3, 0.04, 0x7CF2B0);
        MagicFx.glyphs(ctx.level(), c, 8, RADIUS / 3, 0x7CF2B0);
        ctx.level().playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.2f);
    }
}
