package com.fatemagecraft.necromancy;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Necromancy of the gravekeepers and of Singapore (TYPE-MOON wiki).
 * <ul>
 *   <li>{@link QuothTheRaven}, Bersac Blackmore's: "With the incantation 'Quoth the Raven', he uses Spiritual
 *       Evocation to summon the spirit of a small raven. The raven's caw ... unleashes a shockwave of
 *       magical energy powerful enough to topple the skeletal minions of the Corpse King": the undead round
 *       the caster are struck and thrown down; the living are spared, and so are the caster's own dead.</li>
 *   <li>{@link BiteAndCurse}, Singapore's penanggalan necromancy: "By chanting 'Bite and curse!', the caster
 *       can send the head flying at a target and have it bite down on them." A blindfolded head instead
 *       expels "cursed energy in the form of Spirits through the mouth", as blocking the eyes keeps the
 *       energy from leaking there. Lord El-Melloi II calls the modern spell "a worthless shadow", its curse
 *       weakened by downsizing, so its bite is a light one. The head flies back to its owner.</li>
 * </ul>
 * Gap-fills: every number, the reach of the caw, what the bite and the spirits do, and how a Shrunken Head
 * is made (a head with its skull taken out, sewn shut).
 */
public final class SpiritCrafts {
    private SpiritCrafts() {}

    public static final double CAW_RADIUS = 8;
    public static final int RAVEN_COLOR = 0x2A2A3A;

    /** Whether the raven's caw topples {@code e}: the undead and vampiric, but not the caster's own dead. */
    public static boolean toppled(ServerPlayer caster, LivingEntity e) {
        return e != caster && e.isAlive() && (e.is(EntityTypeTags.UNDEAD) || e.is(ModTags.VAMPIRIC)) && !caster.getUUID().equals(RaisedDead.owner(e));
    }

    public static final class QuothTheRaven extends SignatureCraft {
        public QuothTheRaven() { super(null, null, 15f, 15f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            MagicFx.crows(level, caster, 6);
            MagicFx.shockwave(level, caster.position().add(0, 1.2, 0), (float) CAW_RADIUS, RAVEN_COLOR);
            level.playSound(null, caster.blockPosition(), SoundEvents.PARROT_AMBIENT, SoundSource.PLAYERS, 1.5f, 0.45f);
            DamageSource src = level.damageSources().indirectMagic(caster, caster);
            for (LivingEntity e : around(caster, caster.position(), CAW_RADIUS)) {
                if (!toppled(caster, e)) continue;
                e.hurtServer(level, src, 8f * mystery);
                shove(e, caster.position(), 1.4, 0.5);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, true, true), caster);
            }
        }
    }

    /** The shrunken head the caster holds, or carries: a blindfolded one only if they hold it. */
    public static @Nullable ItemStack head(ServerPlayer p) {
        for (ItemStack s : List.of(p.getMainHandItem(), p.getOffhandItem()))
            if (s.is(ModItems.SHRUNKEN_HEAD.get()) || s.is(ModItems.BLINDFOLDED_HEAD.get())) return s;
        for (ItemStack s : p.getInventory()) if (s.is(ModItems.SHRUNKEN_HEAD.get())) return s;
        return null;
    }

    public static boolean blindfolded(ItemStack head) { return head.is(ModItems.BLINDFOLDED_HEAD.get()); }

    public static final class BiteAndCurse extends SignatureCraft {
        public static final double RANGE = 20;

        public BiteAndCurse() { super(null, null, 10f, 10f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            ItemStack head = head(caster);
            if (head == null) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.bite_no_head").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            DamageSource src = level.damageSources().indirectMagic(caster, caster);
            if (blindfolded(head)) {   // the spirits pour out of the mouth
                for (LivingEntity e : cone(caster, 10, 30)) spirits(caster, e, src, mystery);
                MagicFx.stream(level, MagicFx.mote(0x7A9A8A), caster.getEyePosition(), caster.getEyePosition().add(caster.getViewVector(1f).scale(10)), 2);
                level.playSound(null, caster.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2f, 0.6f);
                return;
            }
            LivingEntity target = aimed(caster, RANGE);
            if (target == null) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.bite_no_target").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            bite(caster, target, src, mystery);
        }
    }

    /** The head flies, bites down, and comes back: a light wound and the curse's misfortune. */
    public static void bite(ServerPlayer caster, LivingEntity target, DamageSource src, float mystery) {
        ServerLevel level = caster.level();
        MagicFx.stream(level, MagicFx.mote(0x6A4A3A), caster.getEyePosition(), target.getEyePosition(), 2);
        MagicFx.curse(level, target.getBoundingBox().getCenter(), 10, 0.3, 0.02);
        level.playSound(null, target.blockPosition(), SoundEvents.FOX_BITE, SoundSource.PLAYERS, 1.2f, 0.6f);
        target.hurtServer(level, src, 3f * mystery);
        target.addEffect(new MobEffectInstance(MobEffects.POISON, (int) (80 * mystery), 0, false, true, true), caster);
        target.addEffect(new MobEffectInstance(ModEffects.MISFORTUNE, (int) (300 * mystery), 0, false, true, true), caster);
    }

    /** Cursed spirits wash over {@code e}: a chill wound, weakness and misfortune. */
    public static void spirits(ServerPlayer caster, LivingEntity e, DamageSource src, float mystery) {
        MagicFx.puff(caster.level(), net.minecraft.core.particles.ParticleTypes.SOUL, e.getBoundingBox().getCenter(), 6, 0.3, 0.02);
        e.hurtServer(caster.level(), src, 2f * mystery);
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) (200 * mystery), 0, false, true, true), caster);
        e.addEffect(new MobEffectInstance(ModEffects.MISFORTUNE, (int) (200 * mystery), 0, false, true, true), caster);
    }
}
