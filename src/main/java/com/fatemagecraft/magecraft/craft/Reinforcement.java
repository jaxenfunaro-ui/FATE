package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Reinforcement (強化): pouring prana into an object to raise what it already is. A blade gets
 * sharper and armour harder. With empty hands the magus reinforces their own body.
 *
 * <ul>
 *   <li>Item: adds {@code max(1, round(mystery))} levels for {@code 60 s × mystery}. Each level is
 *       +{@value #DAMAGE_PER_LEVEL_PCT}% melee damage on a weapon, or −{@value #ARMOR_PER_LEVEL_PCT}%
 *       damage taken per worn piece (capped at −50% total).</li>
 *   <li>Over-reinforcement: past the safe level ({@link #safeLevel}, set by circuit quality), each
 *       extra level is a {@value #SHATTER_PER_LEVEL_PCT}% chance that the item bursts.</li>
 *   <li>Body: Strength, Resistance and Speed for {@code 10 s × mystery}; strength II from mystery 2.5.</li>
 * </ul>
 */
public final class Reinforcement extends Magecraft {
    public static final int DAMAGE_PER_LEVEL_PCT = 20;
    public static final int ARMOR_PER_LEVEL_PCT = 5;
    public static final int SHATTER_PER_LEVEL_PCT = 35;
    private static final int COLOR = 0x9FD8FF;

    public Reinforcement() {
        super(null, 15f, Target.SELF);
    }

    @Override public boolean chantable() { return true; }
    @Override public float castCost(CastContext.Preview preview) { return 15f; }

    @Override
    public void cast(CastContext ctx) {
        apply(ctx.caster(), ctx.data(), ctx.caster().getMainHandItem(), ctx.mystery());
    }

    /** From a gem the item in the off-hand is reinforced (the gem itself is in the main hand). */
    @Override
    public void discharge(JewelContext ctx) {
        float mystery = 1f + ctx.prana() / 200f;
        apply(ctx.caster(), com.fatemagecraft.registry.ModAttachments.get(ctx.caster()), ctx.caster().getOffhandItem(), mystery);
    }

    /** Highest level an item can hold safely for this magus. Quality 1.0 → 3, quality 3.0 → 6. */
    public static int safeLevel(MagusData data) {
        return 2 + Mth.floor(data.circuitQuality() * 1.5f);
    }

    public static boolean canReinforce(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamageableItem();
    }

    public static int activeLevel(ItemStack stack, long gameTime) {
        Reinforced r = stack.get(ModDataComponents.REINFORCED.get());
        return r != null && r.activeAt(gameTime) ? r.level() : 0;
    }

    private static void apply(ServerPlayer player, MagusData data, ItemStack target, float mystery) {
        if (canReinforce(target)) reinforceItem(player, data, target, mystery);
        else reinforceBody(player, mystery);
    }

    /** Returns true if the item survived. */
    public static boolean reinforceItem(ServerPlayer player, MagusData data, ItemStack stack, float mystery) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        int added = Math.max(1, Math.round(mystery));
        int newLevel = activeLevel(stack, now) + added;
        int over = newLevel - safeLevel(data);
        if (over > 0 && player.getRandom().nextFloat() < Math.min(1f, over * SHATTER_PER_LEVEL_PCT / 100f)) {
            shatter(level, player, stack);
            return false;
        }
        long duration = (long) (1200 * mystery);
        stack.set(ModDataComponents.REINFORCED.get(), new Reinforced(newLevel, now + duration));
        level.sendParticles(new DustParticleOptions(COLOR, 0.8f), player.getX(), player.getY(0.6), player.getZ(),
                20, 0.35, 0.35, 0.35, 0);
        level.playSound(null, player, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.4f, 1.8f);
        player.sendOverlayMessage(Component.translatable(over > 0 ? "message.fatemagecraft.reinforced_strained" : "message.fatemagecraft.reinforced",
                stack.getHoverName(), newLevel).withStyle(over > 0 ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        return true;
    }

    private static void shatter(ServerLevel level, ServerPlayer player, ItemStack stack) {
        Component name = stack.getHoverName();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack, 1)),
                player.getX(), player.getY(0.6), player.getZ(), 24, 0.2, 0.2, 0.2, 0.15);
        level.playSound(null, player, SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1.0f, 0.8f);
        level.playSound(null, player, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8f, 0.6f);
        stack.shrink(1);
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.over_reinforced", name).withStyle(ChatFormatting.RED));
    }

    private static void reinforceBody(ServerPlayer player, float mystery) {
        int duration = (int) (200 * mystery);
        int amp = mystery >= 2.5f ? 1 : 0;
        player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, duration, amp));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, duration, 0));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, duration, 0));
        player.level().sendParticles(new DustParticleOptions(COLOR, 1.0f), player.getX(), player.getY(0.5), player.getZ(),
                30, 0.3, 0.6, 0.3, 0);
        player.level().playSound(null, player, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.8f, 1.3f);
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.reinforced_body").withStyle(ChatFormatting.AQUA));
    }

    // ---- damage hooks, called from MagecraftEvents ----

    /** Multiplier on melee damage dealt by {@code attacker} with its main-hand weapon. */
    public static float outgoingMultiplier(LivingEntity attacker) {
        int lvl = activeLevel(attacker.getMainHandItem(), attacker.level().getGameTime());
        return 1f + lvl * DAMAGE_PER_LEVEL_PCT / 100f;
    }

    /** Multiplier on damage taken, from reinforced armour worn by {@code victim}. */
    public static float incomingMultiplier(LivingEntity victim) {
        long now = victim.level().getGameTime();
        int total = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) total += activeLevel(victim.getItemBySlot(slot), now);
        }
        return 1f - Math.min(0.5f, total * ARMOR_PER_LEVEL_PCT / 100f);
    }
}
