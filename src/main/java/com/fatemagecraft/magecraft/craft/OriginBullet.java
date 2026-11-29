package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Origin Bullet (起源弾), Severing and Binding. TYPE-MOON wiki: Kiritsugu's bullets carry his
 * Origin; a magus struck while using magecraft has their Magic Circuits "cut and then tied back
 * together", which "short-circuits" the prana flowing through them, so the stronger the magecraft
 * they defend with, the worse the damage.
 *
 * <ul>
 *   <li>Against a magus with open circuits: {@code 6 + 2 × Mystery} plus 15% of the Od and Mana
 *       flowing through them (capped at 30), circuits slammed shut, any chant broken, and the
 *       circuits left burning at the backlash threshold.</li>
 *   <li>Against anything else: {@code 6 + 2 × Mystery}, and the wound is Severed (no healing) for
 *       {@code 8 + 4 × Mystery} seconds: it was cut and bound back wrong.</li>
 * </ul>
 */
public final class OriginBullet extends SignatureCraft {
    public static final float RANGE = 48;

    public OriginBullet() {
        super(null, Origin.SEVERING_AND_BINDING, 40f, 30f, Target.AIMED);
    }

    public static float baseDamage(float mystery) { return 6f + 2f * mystery; }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        LivingEntity target = aimed(caster, RANGE);
        Vec3 end = target != null ? target.getBoundingBox().getCenter() : aimEnd(caster, RANGE);
        level.playSound(null, caster, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5f, 1.9f);
        MagicFx.beam(caster, end, 4, 0x9A9AA8, 0.35f);
        if (target == null) return;
        hit(caster, level, target, mystery);
    }

    /** Public for tests. */
    public static void hit(ServerPlayer caster, ServerLevel level, LivingEntity target, float mystery) {
        float damage = baseDamage(mystery);
        if (target instanceof ServerPlayer victim) {
            MagusData vd = ModAttachments.get(victim);
            if (vd.isAwakened() && vd.circuitsActive()) {
                damage += Math.min(30f, 0.15f * (vd.od() + vd.mana()));
                if (vd.isChanting()) AriaChant.cancel(victim, vd, "message.fatemagecraft.chant_broken");
                vd.setCircuitsActive(false);
                vd.setCircuitHeat(Math.max(vd.circuitHeat(), MagusBalance.HEAT_BACKLASH));
                victim.sendSystemMessage(Component.translatable("message.fatemagecraft.origin_bullet_struck")
                        .withStyle(ChatFormatting.DARK_RED), true);
                MagusSync.sendNow(victim);
            }
        }
        target.damageCooldownTime = 0;
        target.hurtServer(level, level.damageSources().indirectMagic(caster, caster), damage);
        target.addEffect(new MobEffectInstance(ModEffects.SEVERED, (int) ((8 + 4 * mystery) * 20), 0, false, false, true));
        MagicFx.sparks(level, target.getBoundingBox().getCenter(), 16, 0.3, 0.5, 0.3, 0xC21F35);
    }
}
