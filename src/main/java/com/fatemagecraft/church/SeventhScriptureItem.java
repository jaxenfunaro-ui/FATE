package com.fatemagecraft.church;

import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.util.Aim;
import com.fatemagecraft.vampire.Vampirism;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Seventh Holy Scripture (第七聖典, TYPE-MOON wiki): "although it is called a Scripture, it's
 * actually an enormous pile bunker", "created by the Holy Church in order to renounce the heretical
 * doctrine of Reincarnation". "When a target is hit by it, their Soul is dispersed into
 * nothingness", and what the magazine ejects "is not an empty cartridge, but pages of the holy
 * scripture. For Vampires, this is no different from being directly injected with the holy
 * scripture itself": a "surefire Immortal Killer". It weighs 60 kg; Ciel "uses Reinforcement to
 * make herself strong enough to swing it".
 * <ul>
 *   <li>Hold use to brace it, release to drive the stake ({@value #BRACE} ticks at least).</li>
 *   <li>Without Strength (a body Reinforcement) it cannot be driven, and drags its bearer down.</li>
 *   <li>A vampire it hits loses half its health on top of the blow and its Curse of Restoration;
 *       one it kills has its soul dispersed, so nothing it is can come back ({@link #DISPERSED}).</li>
 * </ul>
 * Damage numbers are a gap-fill.
 */
public class SeventhScriptureItem extends Item {
    public static final int BRACE = 20, COOLDOWN = 40;
    public static final double REACH = 4.5;
    public static final float DRIVE_DAMAGE = 20f;
    /** Entity tag left on whatever the Scripture killed: its soul is gone, so it does not reincarnate. */
    public static final String DISPERSED = "fatemagecraft.soul_dispersed";

    public SeventhScriptureItem(Properties properties) {
        super(properties);
    }

    /** Strong enough to swing 60 kg of iron and unicorn horn. */
    public static boolean canWield(LivingEntity e) {
        return e.hasEffect(MobEffects.STRENGTH) || e instanceof Ciel;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!canWield(player)) {
            if (!level.isClientSide())
                player.sendOverlayMessage(Component.translatable("message.fatemagecraft.scripture_heavy").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.SPEAR; }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!(user instanceof ServerPlayer p) || getUseDuration(stack, user) - remaining < BRACE) return false;
        Aim.Hit hit = Aim.trace(p, REACH);
        drive(p, hit.entity() instanceof LivingEntity target ? target : null, hit.location());
        p.getCooldowns().addCooldown(stack, COOLDOWN);
        return true;
    }

    /** The stake goes in; the magazine ejects scripture pages. */
    public static void drive(LivingEntity wielder, @Nullable LivingEntity target, Vec3 at) {
        if (!(wielder.level() instanceof ServerLevel level)) return;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1f, 0.55f);
        MagicFx.glyphs(level, at, 18, 0.5, Sacraments.HOLY);   // the spent pages
        MagicFx.sparks(level, at, 20, 0.2, 0.2, 0.2, 0xE8ECF4);
        if (target == null) return;
        boolean immortal = Vampirism.isVampiric(target);
        float amount = DRIVE_DAMAGE + (immortal ? target.getMaxHealth() * 0.5f : 0);
        if (immortal) target.addEffect(new MobEffectInstance(ModEffects.PURIFIED, 400, 0, false, true, true));
        var source = wielder instanceof Player pl ? level.damageSources().playerAttack(pl) : level.damageSources().mobAttack(wielder);
        target.addTag(DISPERSED);   // taken off again if it lives
        target.hurtServer(level, source, amount);
        if (target.isAlive()) target.removeTag(DISPERSED);
        Vec3 push = target.position().subtract(wielder.position()).normalize().scale(0.9);
        target.push(push.x, 0.25, push.z);
        target.needsSync = true;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner instanceof LivingEntity e && (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)
                && level.getGameTime() % 20 == 0 && !canWield(e))
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, false, false, true));
    }
}
