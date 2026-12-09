package com.fatemagecraft.matou;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The Matou family's crafts (Phase 12). */
public final class MatouCrafts {
    private MatouCrafts() {}

    /** The Shadow's colour: a near-black violet. */
    public static final int SHADOW = 0x1C1026;

    /**
     * Shadow Tendril: Sakura's Absorption, "a shadow tendril shaped like a spear" that stabs,
     * entangles and drains the magical energy of what it pierces (TYPE-MOON wiki, "Sakura Matou").
     * Range, damage, how long it holds and how much it drains are gap-fills; so is its Water element
     * (the Matou's alignment after implantation) and draining non-magi of their life force as prana.
     */
    public static final class ShadowTendril extends SignatureCraft {
        public static final double RANGE = 14;
        public static final float DAMAGE = 4f, DRAIN = 30f;
        public static final int HOLD_TICKS = 80;

        public ShadowTendril() { super(Element.WATER, null, 16f, 20f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            LivingEntity target = aimed(caster, RANGE);
            Vec3 end = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0) : aimEnd(caster, RANGE);
            MagicFx.tendril(caster, end, 18);
            MagicFx.curse(level, end, 20, 0.4, 0.02);
            level.playSound(null, caster, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.6f, 1.8f);
            if (target == null) return;

            com.fatemagecraft.magecraft.craft.Runes.shadowStrike = true;   // no rune barrier stops the Shadow
            try {
                target.hurtServer(level, level.damageSources().indirectMagic(caster, caster), DAMAGE + 2 * mystery);
            } finally {
                com.fatemagecraft.magecraft.craft.Runes.shadowStrike = false;
            }
            target.setDeltaMovement(Vec3.ZERO);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, HOLD_TICKS, 5, false, false, true));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, HOLD_TICKS, 0, false, false, true));
            float drained = drain(target, DRAIN * mystery);
            data.setMana(data.mana() + drained);
            if (drained > 0) MagicFx.stream(level, MagicFx.mote(Element.WATER.color()), end, caster.getEyePosition(), 3);
        }

        /** Takes up to {@code amount} prana from {@code target}: a magus's mana then Od; anything else gives a quarter as life force. */
        static float drain(LivingEntity target, float amount) {
            if (target instanceof ServerPlayer p) {
                MagusData d = ModAttachments.get(p);
                float fromMana = Math.min(d.mana(), amount);
                d.setMana(d.mana() - fromMana);
                float fromOd = Math.min(d.od(), amount - fromMana);
                d.setOd(d.od() - fromOd);
                return fromMana + fromOd;
            }
            return amount * 0.25f;
        }
    }
}
