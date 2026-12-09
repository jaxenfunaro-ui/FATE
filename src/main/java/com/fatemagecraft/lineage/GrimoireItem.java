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
 *
 * <p>A <b>blade record</b> is a grimoire whose subject is a Noble Phantasm rather than a craft
 * (e.g. {@code fatemagecraft:kanshou}). Only a Tracer can read one, and deciphering it records the
 * blade in their armory as if they had seen it (a gap-fill: in canon Structural Grasp needs the
 * blade itself). Kanshou and Bakuya are recorded together.
 */
public class GrimoireItem extends Item {
    private static final int SCALE = 10; // progress is stored in tenths of a tick
    private static final float OD_FLOOR = 0.10f;
    /** Pages in a blade record, in ticks of study. */
    public static final int BLADE_RECORD_TICKS = 2400;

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

    /** The Noble Phantasm a blade record describes, or null when the grimoire records a craft. */
    public static @Nullable Item blade(GrimoireContent c) {
        if (ModMagecraft.get(c.craft()) != null) return null;
        Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(c.craft());
        return new ItemStack(item).is(com.fatemagecraft.registry.ModTags.NOBLE_PHANTASMS) ? item : null;
    }

    /** The blades a record puts in the armory: the pair together for Kanshou and Bakuya. */
    public static java.util.List<ItemStack> recordedBlades(Item blade) {
        Item kanshou = com.fatemagecraft.projection.ProjectionRegistry.KANSHOU.get(), bakuya = com.fatemagecraft.projection.ProjectionRegistry.BAKUYA.get();
        return blade == kanshou || blade == bakuya
                ? java.util.List.of(new ItemStack(kanshou), new ItemStack(bakuya)) : java.util.List.of(new ItemStack(blade));
    }

    public static ItemStack bladeRecord(Item blade) {
        return written(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(blade), "", true);
    }

    /** Study rate in tenths of a tick of progress per tick. */
    public static int rate(MagusData data, Magecraft craft, boolean ancient) {
        return rate(data, craft.element(), ancient);
    }

    public static int rate(MagusData data, com.fatemagecraft.magus.@Nullable Element element, boolean ancient) {
        float r = data.circuitQuality();
        if (element != null) r *= data.hasElement(element) || data.isAverageOne() ? 1.5f : 0.6f;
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
        Item blade = blade(c);
        if (craft == null && blade == null) return InteractionResult.FAIL;
        if (!data.isAwakened()) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.not_awakened").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (blade != null && !data.canTrace()) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_needs_tracer").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (blade != null ? com.fatemagecraft.projection.ProjectionRegistry.armory(sp).has(new ItemStack(blade)) : data.knows(craft.id())) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_known", subjectName(c)).withStyle(ChatFormatting.GRAY));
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
        Item blade = c == null ? null : blade(c);
        if (craft == null && blade == null) { sp.stopUsingItem(); return; }
        MagusData data = ModAttachments.get(sp);
        int elapsed = 72000 - remaining;
        int color = blade != null ? 0x9BE7FF : elementColor(craft);
        Component name = subjectName(c);

        if (elapsed % 20 == 0) {
            if (data.odFraction() < OD_FLOOR) {
                sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_exhausted").withStyle(ChatFormatting.RED));
                sp.stopUsingItem();
                return;
            }
            data.setOd(data.od() - data.odMax() * 0.01f);
            MagicFx.glyphs(sl, sp.getEyePosition().add(sp.getViewVector(1f).scale(0.6)).subtract(0, 0.3, 0), 2, 0.2, color);
            if (elapsed % 60 == 0) sl.playSound(null, sp, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 0.8f + sp.getRandom().nextFloat() * 0.4f);
        }

        int total = data.studyProgress(c.craft()) + Math.round(com.fatemagecraft.association.Department.studyFactor(sp, c.ancient()) * (blade != null
                ? rate(data, com.fatemagecraft.magus.Element.SWORD, c.ancient()) : rate(data, craft, c.ancient())));
        int needed = (blade != null ? BLADE_RECORD_TICKS : requiredTicks(craft)) * SCALE;
        if (total >= needed) {
            data.setStudyProgress(c.craft(), 0);
            if (blade != null) for (ItemStack b : recordedBlades(blade)) com.fatemagecraft.projection.StructuralGrasp.grasp(sp, b);
            else if (craft instanceof com.fatemagecraft.emiya.TimeAlter)   // one record of Innate Time Control teaches every degree
                com.fatemagecraft.emiya.TimeAlter.all().forEach(m -> data.learn(m.id()));
            else if (com.fatemagecraft.field.Displacement.isAinsworth(craft.id()))   // the Ainsworth grimoire teaches all their feats
                com.fatemagecraft.field.Displacement.ainsworthCrafts().forEach(data::learn);
            else data.learn(craft.id());
            sp.stopUsingItem();
            sl.playSound(null, sp, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 1.2f);
            sl.playSound(null, sp, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
            MagicFx.glyphs(sl, sp.position().add(0, 1.2, 0), 18, 0.6, color);
            if (blade == null)   // a recorded blade already announces itself
                sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_learned", name).withStyle(ChatFormatting.LIGHT_PURPLE));
            MagusSync.sendNow(sp);
        } else {
            data.setStudyProgress(c.craft(), total);
            if (elapsed % 20 == 0) {
                sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_progress", name,
                        Math.round(100f * total / needed)).withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
    }

    /** What the grimoire records: a craft or a blade, by name. */
    private static Component subjectName(GrimoireContent c) {
        Magecraft craft = ModMagecraft.get(c.craft());
        if (craft != null) return craft.displayName();
        Item blade = blade(c);
        return blade != null ? new ItemStack(blade).getHoverName() : Component.literal(c.craft().toString());
    }

    private static int elementColor(Magecraft craft) {
        return craft.element() != null ? craft.element().color() : 0xE7C15C;
    }

    // ---- presentation ---------------------------------------------------------------------

    @Override
    public Component getName(ItemStack stack) {
        GrimoireContent c = content(stack);
        if (c == null || (ModMagecraft.get(c.craft()) == null && blade(c) == null))
            return Component.translatable("item.fatemagecraft.grimoire.blank");
        if (blade(c) != null) return Component.translatable("item.fatemagecraft.grimoire.blade_record", subjectName(c));
        return Component.translatable(c.ancient() ? "item.fatemagecraft.grimoire.ancient" : "item.fatemagecraft.grimoire.written",
                subjectName(c));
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
        if (blade(c) != null) {
            out.accept(Component.translatable("tooltip.fatemagecraft.grimoire_blade_record").withStyle(ChatFormatting.AQUA));
            out.accept(Component.translatable("tooltip.fatemagecraft.grimoire_pages", BLADE_RECORD_TICKS / 20).withStyle(ChatFormatting.DARK_GRAY));
        } else if (craft != null)
            out.accept(Component.translatable("tooltip.fatemagecraft.grimoire_pages", requiredTicks(craft) / 20).withStyle(ChatFormatting.DARK_GRAY));
    }
}
