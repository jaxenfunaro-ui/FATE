package com.fatemagecraft.jewel;

import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.util.Aim;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.phys.Vec3;

/**
 * Zero-chant release (無詠唱) of a gem's stored craft.
 *
 * <p>The work was done in advance. The prana was poured in over days and the formula engraved at
 * the table, so releasing it needs no Aria and does not pass through the caster's circuits. That
 * means it ignores circuit output caps and Circuit Heat entirely; that is the whole point of the
 * discipline. The price is the gem: it breaks completely, every time.
 */
public final class JewelDischarge {
    private JewelDischarge() {}

    /** Below this fraction of capacity the gem's charge is too thin to hold a formula. */
    public static final float MIN_SATURATION = 0.10f;
    /** Bonus when the gem's colour matches one of the caster's elements. */
    public static final float RESONANCE_BONUS = 1.30f;
    private static final double AIM_RANGE = 24.0;

    public static InteractionResult discharge(ServerPlayer player, InteractionHand hand, ItemStack stack, GemItem gem) {
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened()) {
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.not_awakened").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (gem.saturation(stack) < MIN_SATURATION) {
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.gem_too_weak").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }

        JewelCharge charge = GemItem.charge(stack);
        Magecraft craft = charge.inscribed().map(ModMagecraft::get).orElse(null);
        if (craft == null) craft = ModMagecraft.JEWEL_BURST.get();

        Element element = gem.grade().element();
        boolean resonant = element != null && (data.hasElement(element) || data.isAverageOne());
        float prana = charge.storedOd() * (resonant ? RESONANCE_BONUS : 1f);

        ServerLevel level = player.level();
        Vec3 hand3 = player.getEyePosition().add(player.getViewVector(1f).scale(0.6)).subtract(0, 0.3, 0);
        Vec3 center = craft.target() == Magecraft.Target.SELF
                ? player.position().add(0, player.getBbHeight() * 0.5, 0)
                : Aim.trace(player, AIM_RANGE).location();

        shatterEffects(level, stack, gem, hand3);
        if (craft.target() == Magecraft.Target.AIMED) trail(level, hand3, center, gem.grade().color());

        craft.discharge(new JewelContext(player, level, center, prana, element, gem.grade(), resonant));

        // Faithful rule: the vessel is spent. No creative exemption.
        stack.shrink(1);
        player.getCooldowns().addCooldown(stack, 10);
        MagusSync.sendNow(player);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static void shatterEffects(ServerLevel level, ItemStack stack, GemItem gem, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0f, 1.3f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0f, 0.9f);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack, 1)),
                at.x, at.y, at.z, 16, 0.1, 0.1, 0.1, 0.12);
        level.sendParticles(new DustParticleOptions(gem.grade().color(), 1.0f), at.x, at.y, at.z, 12, 0.15, 0.15, 0.15, 0.0);
    }

    private static void trail(ServerLevel level, Vec3 from, Vec3 to, int color) {
        Vec3 d = to.subtract(from);
        int steps = (int) Math.max(1, d.length() * 2);
        var dust = new DustParticleOptions(color, 0.8f);
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.add(d.scale(i / (double) steps));
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }
}
