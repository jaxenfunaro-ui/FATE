package com.fatemagecraft.lineage;

import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A grimoire (TYPE-MOON wiki: "magical books recording spells and Thaumaturgical Systems... similar
 * in function to Magic Crests"). Blank until written at a Magecraft Table; a written one is studied
 * by holding use.
 *
 * <p>Deciphering is slow ("if deciphering a page of a Grimoire takes an hour, then a 500-page tome
 * takes some 20 days"): progress is kept per craft across sessions, so a tome can be read over
 * several sittings and even by passing it around.
 * <ul>
 *   <li>Pages: {@link #requiredTicks} = 400 + 30 × the craft's inscription cost.</li>
 *   <li>Rate per tick: circuit quality × 1.5 if the craft matches one of your elements, × 0.6 if it
 *       has a different element, × 0.75 for an ancient tome.</li>
 *   <li>Reading costs 1% of max Od per second; it stops below 10%.</li>
 * </ul>
 */
public class GrimoireItem extends Item {
    private static final int SCALE = 10; // progress is stored in tenths of a tick
    private static final float OD_FLOOR = 0.10f;

    public GrimoireItem(Properties properties) {
        super(properties);
    }

    public static @Nullable GrimoireContent content(ItemStack stack) {
        return stack.get(ModDataComponents.GRIMOIRE.get());
    }

    public static ItemStack written(Identifier craft, String author, boolean ancient) {
        ItemStack stack = new ItemStack(com.fatemagecraft.registry.ModItems.GRIMOIRE.get());
        stack.set(ModDataComponents.GRIMOIRE.get(), new GrimoireContent(craft, author, ancient));
        return stack;
    }

    public static int requiredTicks(Magecraft craft) {
        return 400 + Math.round(craft.inscriptionCost() * 30);
    }

    /** Study rate in tenths of a tick of progress per tick. */
    public static int rate(MagusData data, Magecraft craft, boolean ancient) {
        float r = data.circuitQuality();
        if (craft.element() != null) r *= data.hasElement(craft.element()) || data.isAverageOne() ? 1.5f : 0.6f;
        if (ancient) r *= 0.75f;
        if (data.origin() == com.fatemagecraft.magus.Origin.PROHIBITION) r *= 1.25f; // forbidden knowledge
        return Math.max(1, Math.round(r * SCALE));
    }

    /** Fraction of the craft this magus has deciphered so far. */
    public static float progress(MagusData data, Magecraft craft) {
        return Mth.clamp(data.studyProgress(craft.id()) / (float) (requiredTicks(craft) * SCALE), 0f, 1f);
    }

    // ---- use ------------------------------------------------------------------------------

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        GrimoireContent c = content(stack);
        if (!(player instanceof ServerPlayer sp)) return c == null ? InteractionResult.PASS : InteractionResult.CONSUME;
        if (c == null) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_blank").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        MagusData data = ModAttachments.get(sp);
        Magecraft craft = ModMagecraft.get(c.craft());
        if (craft == null) return InteractionResult.FAIL;
        if (!data.isAwakened()) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.not_awakened").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (data.knows(craft.id())) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_known", craft.displayName()).withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        sp.startUsingItem(hand);
        sp.level().playSound(null, sp, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.9f);
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.SPYGLASS; }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return;
        GrimoireContent c = content(stack);
        Magecraft craft = c == null ? null : ModMagecraft.get(c.craft());
        if (craft == null) { sp.stopUsingItem(); return; }
        MagusData data = ModAttachments.get(sp);
        int elapsed = 72000 - remaining;

        if (elapsed % 20 == 0) {
            if (data.odFraction() < OD_FLOOR) {
                sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_exhausted").withStyle(ChatFormatting.RED));
                sp.stopUsingItem();
                return;
            }
            data.setOd(data.od() - data.odMax() * 0.01f);
            MagicFx.glyphs(sl, sp.getEyePosition().add(sp.getViewVector(1f).scale(0.6)).subtract(0, 0.3, 0), 2, 0.2, elementColor(craft));
            if (elapsed % 60 == 0) sl.playSound(null, sp, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 0.8f + sp.getRandom().nextFloat() * 0.4f);
        }

        int total = data.studyProgress(craft.id()) + rate(data, craft, c.ancient());
        int needed = requiredTicks(craft) * SCALE;
        if (total >= needed) {
            data.setStudyProgress(craft.id(), 0);
            data.learn(craft.id());
            sp.stopUsingItem();
            sl.playSound(null, sp, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 1.2f);
            sl.playSound(null, sp, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
            MagicFx.glyphs(sl, sp.position().add(0, 1.2, 0), 18, 0.6, elementColor(craft));
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_learned", craft.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
            MagusSync.sendNow(sp);
        } else {
            data.setStudyProgress(craft.id(), total);
            if (elapsed % 20 == 0) {
                sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_progress", craft.displayName(),
                        Math.round(100f * total / needed)).withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
    }

    private static int elementColor(Magecraft craft) {
        return craft.element() != null ? craft.element().color() : 0xE7C15C;
    }

    // ---- presentation ---------------------------------------------------------------------

    @Override
    public Component getName(ItemStack stack) {
        GrimoireContent c = content(stack);
        Magecraft craft = c == null ? null : ModMagecraft.get(c.craft());
        if (craft == null) return Component.translatable("item.fatemagecraft.grimoire.blank");
        return Component.translatable(c.ancient() ? "item.fatemagecraft.grimoire.ancient" : "item.fatemagecraft.grimoire.written",
                craft.displayName());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        GrimoireContent c = content(stack);
        return c != null && c.ancient();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        GrimoireContent c = content(stack);
        if (c == null) {
            out.accept(Component.translatable("tooltip.fatemagecraft.grimoire_blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!c.author().isEmpty())
            out.accept(Component.translatable("tooltip.fatemagecraft.grimoire_author", c.author()).withStyle(ChatFormatting.GRAY));
        if (c.ancient())
            out.accept(Component.translatable("tooltip.fatemagecraft.grimoire_ancient").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        Magecraft craft = ModMagecraft.get(c.craft());
        if (craft != null)
            out.accept(Component.translatable("tooltip.fatemagecraft.grimoire_pages", requiredTicks(craft) / 20).withStyle(ChatFormatting.DARK_GRAY));
    }
}
