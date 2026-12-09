package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.field.Hounouden;
import com.fatemagecraft.field.WorkshopBlockEntity;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Shuku (肅): within Hounouden Rokujyuyonshou Souren Araya has "the ability to crush space itself" (TYPE-MOON wiki,
 * "Souren Araya"). The space where the aimed target stands folds in on it: heavy damage, and it is held a moment as
 * {@link Stillness} holds. Only within the caster's own Hounouden ({@link Hounouden#of}), and only on a target inside it;
 * refused anywhere else.
 * <p>
 * [gap-fill] {@link #DAMAGE} × Mystery, the {@link #HOLD_TICKS} hold, the {@link #RANGE}, the cost of 40 prana.
 */
public final class Shuku extends SignatureCraft {
    /** [gap-fill] Five hearts at Mystery 1. */
    public static final float DAMAGE = 10f;
    /** [gap-fill] Held 2 s in the crushed space. */
    public static final int HOLD_TICKS = 40;
    /** [gap-fill] How far the caster can aim within the building. */
    public static final double RANGE = 32;

    public Shuku() {
        super(null, null, 40f, 40f, Target.AIMED);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        WorkshopBlockEntity w = Hounouden.of(caster);
        if (w == null) {
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.shuku_refused").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        LivingEntity t = aimed(caster, RANGE);
        if (t == null || !w.contains(t.blockPosition())) return;
        Vec3 c = t.getBoundingBox().getCenter();
        fold(level, c);
        Stillness.hold(t, HOLD_TICKS);
        t.hurtServer(level, level.damageSources().indirectMagic(caster, caster), DAMAGE * mystery);
        level.playSound(null, t.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f, 0.5f);
    }

    /** Space folding inward: shells of the Ryougi's black and white closing on the point, then breaking. */
    public static void fold(ServerLevel level, Vec3 c) {
        for (int shell = 3; shell >= 1; shell--) {
            double r = shell * 0.8;
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16, b = Math.PI * (i % 4 + 0.5) / 4;
                MagicFx.motes(level, c.add(Math.cos(a) * Math.sin(b) * r, Math.cos(b) * r, Math.sin(a) * Math.sin(b) * r),
                        1, 0.02, 0.005, shell % 2 == 0 ? Hounouden.YANG : Hounouden.YIN);
            }
        }
        MagicFx.shards(level, c, 14, 0.15, Hounouden.YIN);
        MagicFx.sparks(level, c, 10, 0.2, 0.2, 0.2, Hounouden.YANG);
    }
}
