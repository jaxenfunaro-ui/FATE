package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A Primeval Battery (TYPE-MOON wiki, "Atrum Galliasta"): a Mystic Code descended from the Baghdad
 * Battery; Atrum laces its electricity with his own magical energy and it strikes as lightning shaped
 * like a hand or a dragon. Filled like a gem up to {@value #CAPACITY}; use spends {@value #COST} for a
 * bolt of {@value #DAMAGE} at up to {@value #RANGE} blocks. [gap-fill: every number]
 */
public class PrimevalBatteryItem extends MysticCodeItem {
    public static final float CAPACITY = 300f, COST = 30f, DAMAGE = 10f;
    public static final double RANGE = 24;

    public PrimevalBatteryItem(Properties p) { super(p, CAPACITY); }

    @Override protected boolean toggleOnSneakUse() { return false; }

    @Override
    protected InteractionResult useCode(ServerLevel level, ServerPlayer p, InteractionHand hand, ItemStack stack) {
        return strike(p, stack) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Public for tests. */
    public boolean strike(ServerPlayer p, ItemStack stack) {
        if (storedOd(stack) < COST) return false;
        setStoredOd(stack, storedOd(stack) - COST);
        LivingEntity t = SignatureCraft.aimed(p, RANGE);
        var end = t != null ? t.getBoundingBox().getCenter() : SignatureCraft.aimEnd(p, RANGE);
        MagicFx.beam(p, end, 5, 0xEAF4FF, 0.2f);
        MagicFx.sparks(p.level(), end, 24, 0.4, 0.4, 0.4, 0x9CD8FF);
        p.level().playSound(null, p, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8f, 1.4f);
        if (t != null) {
            t.damageCooldownTime = 0;
            t.hurtServer(p.level(), p.level().damageSources().indirectMagic(p, p), DAMAGE);
        }
        return true;
    }
}
