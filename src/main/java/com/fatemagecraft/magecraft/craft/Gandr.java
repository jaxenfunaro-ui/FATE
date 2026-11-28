package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Gandr (ガンド): a Northern European curse fired by pointing a finger. The black-red bolt makes
 * the target sick: magic damage, Weakness and, at higher Mystery, Nausea.
 *
 * <p>Magi with at least {@value #MACHINE_GUN_CIRCUITS} circuits can pour enough prana through at
 * once to fire it as a <b>Gandr machine gun</b>: {@code 4 + (circuits − 40) / 10} bolts, one every
 * {@value #BURST_INTERVAL} ticks, paid for up front.
 */
public final class Gandr extends Magecraft {
    public static final int MACHINE_GUN_CIRCUITS = 40;
    public static final float COST_PER_SHOT = 6f;
    public static final int BURST_INTERVAL = 2;
    private static final float SPEED = 2.4f;

    public Gandr() {
        super(null, 12f, Target.AIMED);
    }

    @Override public boolean chantable() { return true; }

    public static int shots(MagusData data) {
        int c = data.circuitQuantity();
        return c < MACHINE_GUN_CIRCUITS ? 1 : 4 + (c - MACHINE_GUN_CIRCUITS) / 10;
    }

    @Override
    public float castCost(CastContext.Preview p) {
        return COST_PER_SHOT * shots(p.data());
    }

    @Override
    public void cast(CastContext ctx) {
        int shots = shots(ctx.data());
        fire(ctx.caster(), ctx.mystery(), shots > 1);
        if (shots > 1) ctx.data().queueGandr(shots - 1, ctx.mystery());
    }

    /** From a gem: one heavy curse, its Mystery set by the stored prana (a full Ruby ≈ 5). */
    @Override
    public void discharge(JewelContext ctx) {
        fire(ctx.caster(), 1f + ctx.prana() / 100f, false);
    }

    /** Fires the rest of a machine-gun burst. Called every tick from the player tick. */
    public static void tickBurst(ServerPlayer player, MagusData data) {
        if (data.gandrShots() <= 0 || player.tickCount % BURST_INTERVAL != 0) return;
        data.consumeGandrShot();
        fire(player, data.gandrMystery(), true);
    }

    public static GandrEntity fire(ServerPlayer player, float mystery, boolean burst) {
        ServerLevel level = player.level();
        GandrEntity bolt = new GandrEntity(level, player, mystery);
        bolt.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, SPEED, burst ? 2.5f : 0.3f);
        level.addFreshEntity(bolt);
        level.playSound(null, player, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, burst ? 0.35f : 0.7f,
                1.6f + player.getRandom().nextFloat() * 0.3f);
        return bolt;
    }
}
