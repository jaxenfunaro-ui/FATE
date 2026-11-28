package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.util.Aim;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Projection (投影, Gradation Air): making an object out of prana from the image of one.
 *
 * <p><b>Projection</b> (any magus): a hollow copy of a tool, weapon or armour piece. It has no
 * enchantments, only a quarter of its durability left, and fades after {@code 30 s × mystery}.
 *
 * <p><b>Tracing</b> (トレース・オン; Sword element or Sword Origin, {@link MagusData#canTrace()}):
 * a faithful copy of a <i>melee weapon</i>, enchantments included and at full durability. It lasts
 * {@code 2 min × mystery}, and its cost grows with the enchantments being reproduced.
 *
 * <p>What is copied, in order: the item held by the entity in the crosshair (mob, armour stand, item
 * frame, dropped item, up to {@value #SCAN_RANGE} blocks), then the caster's off-hand, then their
 * main hand. With nothing to copy, the magus projects the image every magus knows: an iron sword.
 * Projections of Projections are not possible.
 */
public final class Projection extends Magecraft {
    public static final double SCAN_RANGE = 24;
    public static final float BASE_COST = 30f;
    public static final float TRACE_BASE_COST = 20f;
    public static final float TRACE_COST_PER_ENCHANT_LEVEL = 6f;
    private static final int PROJECTION_COLOR = 0x7FD3FF;
    private static final int TRACE_COLOR = 0x9BE7FF;

    public Projection() {
        super(Element.SWORD, BASE_COST, Target.SELF);
    }

    @Override public boolean chantable() { return true; }

    @Override
    public float castCost(CastContext.Preview p) {
        if (!p.data().canTrace()) return BASE_COST;
        return TRACE_BASE_COST + TRACE_COST_PER_ENCHANT_LEVEL * enchantLevels(source(p.caster(), true));
    }

    @Override
    public void cast(CastContext ctx) {
        project(ctx.caster(), ctx.data(), ctx.mystery());
    }

    @Override
    public void discharge(JewelContext ctx) {
        project(ctx.caster(), ModAttachments.get(ctx.caster()), 1f + ctx.prana() / 200f);
    }

    /** Creates the copy and hands it to the caster. Returns it (empty if nothing was made). */
    public static ItemStack project(ServerPlayer player, MagusData data, float mystery) {
        boolean trace = data.canTrace();
        ItemStack image = source(player, trace);
        ServerLevel level = player.level();
        long now = level.getGameTime();

        ItemStack copy;
        if (trace) {
            copy = image.copyWithCount(1);
            copy.setDamageValue(0);
            copy.remove(ModDataComponents.REINFORCED.get());
        } else {
            copy = new ItemStack(image.getItem());
            copy.setDamageValue(copy.getMaxDamage() * 3 / 4);
        }
        long life = (long) ((trace ? 2400 : 600) * mystery);
        copy.set(ModDataComponents.PROJECTED.get(), new Projected(now + life, trace));

        if (player.getMainHandItem().isEmpty()) player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, copy);
        else player.getInventory().placeItemBackInInventory(copy, net.minecraft.util.Prediction.SERVER_ONLY);

        int color = trace ? TRACE_COLOR : PROJECTION_COLOR;
        Vec3 hand = player.getEyePosition().add(player.getViewVector(1f).scale(0.6)).subtract(0, 0.35, 0);
        for (int i = 0; i < 24; i++) {
            double t = i / 23.0;
            level.sendParticles(new DustParticleOptions(color, 0.7f), hand.x + (t - 0.5) * 0.2, hand.y - 0.6 + t * 1.0,
                    hand.z, 1, 0.05, 0, 0.05, 0);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z, 10, 0.15, 0.3, 0.15, 0.05);
        level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, trace ? 1.4f : 1.0f);
        player.sendOverlayMessage(Component.translatable(trace ? "message.fatemagecraft.traced" : "message.fatemagecraft.projected",
                copy.getHoverName()).withStyle(trace ? ChatFormatting.AQUA : ChatFormatting.DARK_AQUA));
        return copy;
    }

    /** The image to copy. Falls back to an iron sword. */
    public static ItemStack source(ServerPlayer player, boolean trace) {
        Entity looked = Aim.trace(player, SCAN_RANGE).entity();
        ItemStack fromEntity = switch (looked) {
            case ItemEntity item -> item.getItem();
            case ItemFrame frame -> frame.getItem();
            case LivingEntity living -> living.getMainHandItem();
            case null, default -> ItemStack.EMPTY;
        };
        for (ItemStack candidate : new ItemStack[]{fromEntity, player.getOffhandItem(), player.getMainHandItem()}) {
            if (copyable(candidate, trace)) return candidate;
        }
        return new ItemStack(Items.IRON_SWORD);
    }

    public static boolean copyable(ItemStack stack, boolean trace) {
        if (stack.isEmpty() || !stack.isDamageableItem() || stack.has(ModDataComponents.PROJECTED.get())) return false;
        return !trace || isMeleeWeapon(stack);
    }

    public static boolean isMeleeWeapon(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS)
                || stack.is(Items.MACE) || stack.is(Items.TRIDENT);
    }

    private static int enchantLevels(ItemStack stack) {
        ItemEnchantments ench = stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        int sum = 0;
        for (Object2IntMap.Entry<Holder<Enchantment>> e : ench.entrySet()) sum += e.getIntValue();
        return sum;
    }

    // ---- fading, called from MagecraftEvents ----

    public static boolean isExpired(ItemStack stack, long gameTime) {
        Projected p = stack.get(ModDataComponents.PROJECTED.get());
        return p != null && p.expiredAt(gameTime);
    }

    /** Remaining ticks before the copy fades, or -1 if the stack is not a projection. */
    public static long remaining(ItemStack stack, long gameTime) {
        Projected p = stack.get(ModDataComponents.PROJECTED.get());
        return p == null ? -1 : Math.max(0, p.expiresAt() - gameTime);
    }

    /** The copy comes apart into motes of prana. */
    public static void fadeEffects(ServerLevel level, Vec3 at, ItemStack stack) {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack, 1)),
                at.x, at.y, at.z, 12, 0.15, 0.15, 0.15, 0.08);
        level.sendParticles(new DustParticleOptions(PROJECTION_COLOR, 0.8f), at.x, at.y, at.z, 16, 0.2, 0.3, 0.2, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6f, 1.6f);
    }
}
