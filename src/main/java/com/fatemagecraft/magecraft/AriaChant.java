package com.fatemagecraft.magecraft;

import net.minecraft.world.phys.Vec3;
import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Aria (詠唱) state machine, server side.
 *
 * <pre>
 *   idle ──chant key──▶ chanting ──segment every {@value #SEGMENT_TICKS} ticks──▶ … ──last segment──▶ cast ─▶ idle
 *                          │
 *                          ├─ chant key again ─▶ cancelled (no cost)
 *                          ├─ circuits close  ─▶ cancelled
 *                          └─ caster is hurt  ─▶ broken: +{@value #BREAK_HEAT} heat, no cast
 * </pre>
 *
 * <ul>
 *   <li>Single-Action is 1 segment, Single-Line 3, Full Aria 10. A Magic Crest removes
 *       {@link com.fatemagecraft.magus.MagicCrest#ariaReduction} segments (never below 1); the
 *       Mystery is still that of the full tier, which is the point of inheriting a crest.</li>
 *   <li>Mystery = {@link AriaTier#mysteryMultiplier()} × circuit quality.</li>
 *   <li>The cost is paid when the chant completes, through {@link PranaService#channel}, so the
 *       element discount, quality, Azoth Dagger and overdraw heat all apply.</li>
 * </ul>
 */
public final class AriaChant {
    private AriaChant() {}

    public static final int SEGMENT_TICKS = 10;
    public static final float BREAK_HEAT = 12f;
    /** Gold of the chant circle and its glyphs. */
    public static final int CHANT_COLOR = 0xF2C45A;
    /** Verse lines in the lang file; the HUD sings them in turn as segments complete. */
    public static final int VERSES = 10;

    // =====================================================================================
    // Selection
    // =====================================================================================

    /** Crafts that can be sung (learnt, then crest-only), in learning order. */
    public static List<Magecraft> chantableKnown(MagusData data) {
        List<Magecraft> out = new ArrayList<>();
        for (Identifier id : data.castableCrafts()) {
            Magecraft m = ModMagecraft.get(id);
            if (m != null && m.chantable()) out.add(m);
        }
        return out;
    }

    /** The selected craft if it is still known and chantable, otherwise the first one known. */
    public static @Nullable Magecraft selected(MagusData data) {
        List<Magecraft> known = chantableKnown(data);
        if (known.isEmpty()) return null;
        return data.selectedCraft()
                .flatMap(id -> known.stream().filter(m -> m.id().equals(id)).findFirst())
                .orElse(known.getFirst());
    }

    public static void cycleCraft(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        List<Magecraft> known = chantableKnown(data);
        if (known.isEmpty()) {
            overlay(player, Component.translatable("message.fatemagecraft.no_chantable_crafts").withStyle(ChatFormatting.GRAY));
            return;
        }
        Magecraft current = selected(data);
        Magecraft next = known.get((known.indexOf(current) + 1) % known.size());
        data.setSelectedCraft(next.id());
        overlay(player, Component.translatable("message.fatemagecraft.selected_craft", next.displayName(),
                Component.translatable(data.selectedAria().translationKey())).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public static void cycleAria(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        data.setSelectedAria(data.selectedAria().next());
        AriaTier t = data.selectedAria();
        overlay(player, Component.translatable("message.fatemagecraft.selected_aria",
                Component.translatable(t.translationKey()), t.count(),
                "%.1f".formatted(t.mysteryMultiplier())).withStyle(ChatFormatting.GOLD));
    }

    /** Segments actually sung: the tier's count less the crest's reduction, at least one. */
    public static int requiredSegments(MagusData data, Magecraft craft, AriaTier tier) {
        int reduction = data.crest().map(c -> c.ariaReduction(craft.id())).orElse(0);
        return Math.max(1, tier.count() - reduction);
    }

    // =====================================================================================
    // Start / cancel
    // =====================================================================================

    /** Chant key: starts the selected chant, or cancels the one in progress. */
    public static void toggle(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        if (data.isChanting()) {
            cancel(player, data, "message.fatemagecraft.chant_cancelled");
            return;
        }
        var kept = com.fatemagecraft.magecraft.craft.AtlasCrafts.release(player);   // Memory Partition: a formula held in a room
        if (kept != null) {
            Magecraft k = ModMagecraft.get(kept.craft());
            if (k != null) castNow(player, data, k, kept.tier());
            return;
        }
        Magecraft craft = selected(data);
        if (craft == null) {
            overlay(player, Component.translatable("message.fatemagecraft.no_chantable_crafts").withStyle(ChatFormatting.GRAY));
            return;
        }
        start(player, craft, data.selectedAria());
    }

    /** Begins a chant. Returns false (with a message) if the magus cannot sing it now. */
    public static boolean start(ServerPlayer player, Magecraft craft, AriaTier tier) {
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened()) {
            overlay(player, Component.translatable("message.fatemagecraft.not_awakened").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (!data.circuitsActive()) {
            overlay(player, Component.translatable("message.fatemagecraft.table_needs_circuits").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!craft.chantable() || !data.canCast(craft.id()) || tier == AriaTier.NONE) return false;
        if (tier.ordinal() > craft.maxAria().ordinal()) tier = craft.maxAria();
        if (craft.origin() != null && data.origin() != craft.origin()) {
            overlay(player, Component.translatable("message.fatemagecraft.origin_foreign",
                    Component.translatable(craft.origin().translationKey())).withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (craft == com.fatemagecraft.registry.ModMagecraft.GANDR.get() && com.fatemagecraft.matou.Matou.barsCurses(player)) {
            overlay(player, Component.translatable("message.fatemagecraft.worms_bar_curses").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (player.hasEffect(com.fatemagecraft.registry.ModEffects.TABOO)) {
            overlay(player, Component.translatable("message.fatemagecraft.taboo_forbids").withStyle(ChatFormatting.DARK_PURPLE));
            return false;
        }

        data.startChant(craft.id(), tier, com.fatemagecraft.mysticcode.JewelStaffItem.verses(player, requiredSegments(data, craft, tier)));
        MagicFx.circle(player, data.ariaRequired() * SEGMENT_TICKS + 8, CHANT_COLOR, data.ariaRequired());
        player.level().playSound(null, player, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6f, 1.4f);
        MagusSync.sendNow(player);
        return true;
    }

    public static void cancel(ServerPlayer player, MagusData data, String messageKey) {
        if (!data.isChanting()) return;
        data.clearAria();
        MagicFx.circleStop(player);
        overlay(player, Component.translatable(messageKey).withStyle(ChatFormatting.GRAY));
        MagusSync.sendNow(player);
    }

    /** A hit breaks concentration: the chant collapses and the half-built formula burns. */
    public static void onHurt(ServerPlayer player, float amount) {
        MagusData data = ModAttachments.get(player);
        if (!data.isChanting() || amount <= 0) return;
        if (com.fatemagecraft.magecraft.craft.AtlasCrafts.partitioned(player)) return;   // another room holds the formula
        data.setCircuitHeat(data.circuitHeat() + BREAK_HEAT);
        player.level().playSound(null, player, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 0.6f);
        data.clearAria();
        MagicFx.circleStop(player);
        MagicFx.shards(player.level(), player.position().add(0, 0.2, 0), 14, 0.18, CHANT_COLOR);
        overlay(player, Component.translatable("message.fatemagecraft.chant_broken").withStyle(ChatFormatting.RED));
        com.fatemagecraft.magic.Paths.chantBroken(player);   // the failed formula may set as an Ether Clump
        MagusSync.sendNow(player);
    }

    // =====================================================================================
    // Tick
    // =====================================================================================

    public static void tick(ServerPlayer player, MagusData data) {
        if (!data.isChanting()) return;
        if (!data.circuitsActive()) {
            data.clearAria();
            MagicFx.circleStop(player);
            return;
        }
        int ticks = data.tickChant();
        ServerLevel level = player.level();
        if (ticks % SEGMENT_TICKS != 0) {
            if (ticks % 2 == 0) circle(level, player, data.ariaProgress(), data.ariaRequired(), false);
            return;
        }

        int progress = data.ariaProgress() + 1;
        data.setAria(data.ariaTier(), progress);
        circle(level, player, progress, data.ariaRequired(), true);
        level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f,
                0.7f + 0.9f * progress / data.ariaRequired());

        if (progress >= data.ariaRequired()) complete(player, data);
    }

    private static void complete(ServerPlayer player, MagusData data) {
        Magecraft craft = data.chantCraft().map(ModMagecraft::get).orElse(null);
        AriaTier tier = data.ariaTier();
        data.clearAria();
        if (craft == null) return;
        if (castNow(player, data, craft, tier)) com.fatemagecraft.magecraft.craft.AtlasCrafts.keep(player, craft.id(), tier);
    }

    /** Pays for and performs a craft whose formula is complete; false if the prana could not be drawn. */
    public static boolean castNow(ServerPlayer player, MagusData data, Magecraft craft, AriaTier tier) {
        var preview = new CastContext.Preview(player, data, tier);
        float cost = craft.castCost(preview) * tier.costMultiplier() * com.fatemagecraft.association.Department.costFactor(player, craft);
        var result = PranaService.channel(player, data, cost, craft.element());
        if (!result.success()) {
            player.level().playSound(null, player, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 1.6f);
            overlay(player, Component.translatable(result.failure() == PranaService.Failure.CIRCUITS_CLOSED
                    ? "message.fatemagecraft.table_needs_circuits" : "message.fatemagecraft.chant_fizzled")
                    .withStyle(ChatFormatting.RED));
            MagusSync.sendNow(player);
            return false;
        }
        craft.cast(new CastContext(player, player.level(), data, tier, CastContext.mystery(data, tier) * com.fatemagecraft.mysticcode.TuningSetItem.boost(player)
                * com.fatemagecraft.association.Archaeology.mysteryFactor(player)
                * com.fatemagecraft.witchcraft.Sacrifice.mysteryFactor(player)
                * com.fatemagecraft.field.WorkshopService.mysteryFactor(player), result.paid()));
        com.fatemagecraft.lineage.LineageService.onCast(player, data, craft.id());
        com.fatemagecraft.association.Luxcarta.onChant(player, craft.id());   // royalties where a sphere sees it
        com.fatemagecraft.association.ModernTheory.witness(player, craft.id());   // seen cast, to be deciphered
        MagusSync.sendNow(player);
        return true;
    }

    /** A magic circle at the caster's feet, filling in as the verses are sung. */
    private static void circle(ServerLevel level, ServerPlayer player, int progress, int required, boolean pulse) {
        double radius = 0.9 + 0.6 * progress / (double) Math.max(1, required);
        int points = pulse ? 28 : 10;
        double phase = player.tickCount * 0.08;
        // The circle itself is a rendered effect (MagicFx.circle, started with the chant); each
        // completed verse releases glyphs that rise from its rim.
        if (!pulse) return;
        for (int i = 0; i < 6; i++) {
            double a = phase + i * (Math.PI * 2 / 6);
            MagicFx.glyphs(level, new Vec3(player.getX() + Math.cos(a) * radius, player.getY() + 0.15,
                    player.getZ() + Math.sin(a) * radius), 1, 0.05, CHANT_COLOR);
        }
        MagicFx.motes(level, player.position().add(0, 1.1, 0), 4, 0.35, 0.02, CHANT_COLOR);
    }

    private static void overlay(ServerPlayer player, Component c) {
        player.sendOverlayMessage(c);
    }
}
