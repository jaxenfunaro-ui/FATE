package com.fatemagecraft.lineage;

import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.item.MagicCrestItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lineage and learning: everything a magus does at the Magecraft Table to build a family's
 * Mystery, plus the Magic Crest's behaviour in the body. Canon from the TYPE-MOON wiki (Magic
 * Crest, Grimoire) is quoted where it drives a rule.
 *
 * <ul>
 *   <li><b>Found a lineage</b>: "the first generation of a family's Magic Crest is developed by
 *       implanting a fragment of some lost Phantasmal Species or Mystic Code, called a 'Core'".
 *       Consumes a {@code #fatemagecraft:crest_cores} item and {@value #FOUND_LEVELS} levels;
 *       the rejection is "far stronger" than inheriting.</li>
 *   <li><b>Engrave</b> a craft you can cast into your crest (prana + levels); the crest holds
 *       {@link MagicCrest#capacity()} formulae.</li>
 *   <li><b>Refine</b>: spend experience to grow the crest toward tier 10. Casting crafts stored in
 *       the crest also refines it a little.</li>
 *   <li><b>Write a grimoire</b> of a craft you can cast onto a blank grimoire.</li>
 *   <li><b>Split a branch crest</b> (tier 3+): "a Crest Split from a much more historied family";
 *       the recipient's crest is half the tier and carries half the formulae, and the source crest
 *       loses a tier ("this method does damage the original parent Magic Crest").</li>
 *   <li><b>Graft</b> (using a crest item): rejection scales with how much magecraft the crest
 *       holds; a crest with none causes "virtually no rejection" (Gray's Blackmore crest), and your
 *       own family's crest rejects far less. Grafting makes you that lineage's heir.</li>
 *   <li><b>Preservation</b>: "whenever the magus gets heavily injured, the Magic Crest is capable
 *       of keeping them alive for as long as there is still magical energy inside their body".</li>
 * </ul>
 */
public final class LineageService {
    private LineageService() {}

    public static final int FOUND_LEVELS = 10;
    public static final int SPLIT_MIN_TIER = 3;
    public static final int REFINE_PER_LEVEL = 10;
    public static final int REFINE_LEVELS_PER_CLICK = 5;
    public static final int REFINE_ON_CAST = 2;
    public static final double TABLE_REACH = 6.0;

    public enum Action { FOUND, ENGRAVE, REFINE, WRITE, SPLIT, AWAKEN_ORIGIN, CUT_EYE }

    public static final int AWAKEN_LEVELS = 30;

    /** Which table each player has open (server side, transient). */
    private static final Map<UUID, BlockPos> OPEN_TABLES = new ConcurrentHashMap<>();

    public static void openedTable(ServerPlayer player, BlockPos pos) {
        OPEN_TABLES.put(player.getUUID(), pos.immutable());
    }

    private static boolean atTable(ServerPlayer player) {
        BlockPos pos = OPEN_TABLES.get(player.getUUID());
        return pos != null && player.level().getBlockState(pos).getBlock() instanceof com.fatemagecraft.jewel.MagecraftTableBlock
                && player.position().distanceTo(Vec3.atCenterOf(pos)) <= TABLE_REACH;
    }

    /** Handles a button press from the table screen. Returns true if something changed. */
    public static boolean act(ServerPlayer player, Action action, @Nullable Identifier craftId) {
        if (!atTable(player)) return fail(player, "message.fatemagecraft.table_too_far");
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened()) return fail(player, "message.fatemagecraft.not_awakened");
        Magecraft craft = craftId == null ? null : ModMagecraft.get(craftId);
        boolean done = switch (action) {
            case FOUND -> found(player, data);
            case ENGRAVE -> craft != null && engrave(player, data, craft);
            case REFINE -> refine(player, data);
            case WRITE -> craft != null && write(player, data, craft);
            case SPLIT -> split(player, data);
            case AWAKEN_ORIGIN -> awakenOrigin(player, data);
            case CUT_EYE -> cutEye(player);
        };
        if (done) MagusSync.sendNow(player);
        return done;
    }

    // =====================================================================================
    // Table actions
    // =====================================================================================

    public static boolean found(ServerPlayer player, MagusData data) {
        if (data.crest().isPresent()) return fail(player, "message.fatemagecraft.crest_occupied");
        int core = findSlot(player, s -> s.is(ModTags.CREST_CORES) && !s.has(com.fatemagecraft.registry.ModDataComponents.PROJECTED.get()));
        if (core < 0) return fail(player, "message.fatemagecraft.found_needs_core");
        if (!player.hasInfiniteMaterials() && player.experienceLevel < FOUND_LEVELS) return fail(player, "message.fatemagecraft.not_enough_levels", FOUND_LEVELS);
        String lineage = player.getName().getString();
        player.getInventory().removeItem(core, 1);
        if (!player.hasInfiniteMaterials()) player.giveExperienceLevels(-FOUND_LEVELS);
        data.setCrest(new MagicCrest(1, lineage, List.of()));
        data.setBloodline(lineage);
        // A foreign Core: the strongest rejection there is.
        reject(player, 12000, 1);
        ritualFx(player, 0x3BE8A0);
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.lineage_founded", lineage).withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    public static boolean engrave(ServerPlayer player, MagusData data, Magecraft craft) {
        MagicCrest crest = data.crest().orElse(null);
        if (crest == null) return fail(player, "message.fatemagecraft.no_crest");
        if (!data.knows(craft.id())) return fail(player, "message.fatemagecraft.engrave_unknown", craft.displayName());
        if (crest.stores(craft.id())) return fail(player, "message.fatemagecraft.engrave_already", craft.displayName());
        if (crest.storedCrafts().size() >= crest.capacity()) return fail(player, "message.fatemagecraft.crest_full", crest.capacity());
        int levels = engraveLevels(crest) - com.fatemagecraft.association.Department.engraveDiscount(player);
        if (!player.hasInfiniteMaterials() && player.experienceLevel < levels) return fail(player, "message.fatemagecraft.not_enough_levels", levels);
        if (!PranaService.channel(player, data, craft.inscriptionCost() * 3, craft.element()).success())
            return fail(player, "message.fatemagecraft.insufficient_prana");
        if (!player.hasInfiniteMaterials()) player.giveExperienceLevels(-levels);
        data.setCrest(crest.withCraft(craft.id()));
        ritualFx(player, craft.element() != null ? craft.element().color() : 0xE7C15C);
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.engraved", craft.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    public static int engraveLevels(MagicCrest crest) {
        return 2 + crest.tier();
    }

    public static boolean refine(ServerPlayer player, MagusData data) {
        MagicCrest crest = data.crest().orElse(null);
        if (crest == null) return fail(player, "message.fatemagecraft.no_crest");
        if (crest.isMaxTier()) return fail(player, "message.fatemagecraft.crest_max");
        int levels = player.hasInfiniteMaterials() ? REFINE_LEVELS_PER_CLICK : Math.min(REFINE_LEVELS_PER_CLICK, player.experienceLevel);
        if (levels <= 0) return fail(player, "message.fatemagecraft.not_enough_levels", 1);
        if (!player.hasInfiniteMaterials()) player.giveExperienceLevels(-levels);
        MagicCrest refined = crest.refined(levels * REFINE_PER_LEVEL);
        data.setCrest(refined);
        ritualFx(player, 0x9FFFD6);
        player.sendOverlayMessage(Component.translatable(refined.tier() > crest.tier()
                ? "message.fatemagecraft.crest_tier_up" : "message.fatemagecraft.crest_refined", refined.tier())
                .withStyle(refined.tier() > crest.tier() ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        return true;
    }

    /**
     * Origin Awakening: Araya Souren forced dormant Origins awake. The ritual costs
     * {@value #AWAKEN_LEVELS} levels and leaves the magus shaken; the Origin is one of the six at random.
     */
    public static boolean awakenOrigin(ServerPlayer player, MagusData data) {
        if (data.origin().isAwakened()) return fail(player, "message.fatemagecraft.origin_already",
                Component.translatable(data.origin().translationKey()));
        if (!player.hasInfiniteMaterials() && player.experienceLevel < AWAKEN_LEVELS)
            return fail(player, "message.fatemagecraft.not_enough_levels", AWAKEN_LEVELS);
        if (!player.hasInfiniteMaterials()) player.giveExperienceLevels(-AWAKEN_LEVELS);
        var origin = com.fatemagecraft.magus.MagusAwakening.awakenOrigin(data, player.getRandom());
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false, true));
        ritualFx(player, 0xF4F4FF);
        player.sendSystemMessage(Component.translatable("message.fatemagecraft.origin_awakened",
                Component.translatable(origin.translationKey())).withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    /** Levels a Lehrman jewel eye costs to cut. */
    public static final int CUT_EYE_LEVELS = 10;

    /**
     * The Lehrman family "use a specific cut of gemstones to create artificial Mystic Eyes" (TYPE-MOON
     * wiki): Yvette's Flame eye is cut from ruby, her Compulsion eye from gold, her Seeing Emotions
     * eye from malachite. Cuts the gem (or gold) in the main hand into an unattuned artificial eye.
     */
    public static com.fatemagecraft.eye.@Nullable MysticEyeType lehrmanCut(ItemStack material) {
        if (material.is(ModItems.RUBY.get())) return com.fatemagecraft.eye.MysticEyeType.FLAME;
        if (material.is(net.minecraft.world.item.Items.GOLD_INGOT)) return com.fatemagecraft.eye.MysticEyeType.COMPULSION;
        if (material.is(ModItems.MALACHITE.get())) return com.fatemagecraft.eye.MysticEyeType.SEEING_EMOTIONS;
        return null;
    }

    public static boolean cutEye(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        var type = lehrmanCut(held);
        if (type == null) return fail(player, "message.fatemagecraft.cut_eye_material");
        if (!player.hasInfiniteMaterials() && player.experienceLevel < CUT_EYE_LEVELS)
            return fail(player, "message.fatemagecraft.not_enough_levels", CUT_EYE_LEVELS);
        if (!player.hasInfiniteMaterials()) player.giveExperienceLevels(-CUT_EYE_LEVELS);
        held.shrink(1);
        player.getInventory().placeItemBackInInventory(com.fatemagecraft.eye.EyeService.eyeItem(type, com.fatemagecraft.eye.EyeBond.ARTIFICIAL),
                Prediction.SERVER_ONLY);
        player.level().playSound(null, player, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1f, 1.3f);
        ritualFx(player, type.rank().color(0));
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.eye_cut", Component.translatable(type.translationKey()))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    public static boolean write(ServerPlayer player, MagusData data, Magecraft craft) {
        if (craft.origin() != null) return fail(player, "message.fatemagecraft.origin_unwritable", craft.displayName());
        if (!data.canCast(craft.id())) return fail(player, "message.fatemagecraft.engrave_unknown", craft.displayName());
        int blank = findSlot(player, s -> s.is(ModItems.GRIMOIRE.get()) && GrimoireItem.content(s) == null);
        if (blank < 0) return fail(player, "message.fatemagecraft.write_needs_blank");
        if (!player.hasInfiniteMaterials() && player.experienceLevel < 1) return fail(player, "message.fatemagecraft.not_enough_levels", 1);
        if (!PranaService.channel(player, data, craft.inscriptionCost() * 2, craft.element()).success())
            return fail(player, "message.fatemagecraft.insufficient_prana");
        if (!player.hasInfiniteMaterials()) player.giveExperienceLevels(-1);
        player.getInventory().removeItem(blank, 1);
        player.getInventory().placeItemBackInInventory(GrimoireItem.written(craft.id(), player.getName().getString(), false), Prediction.SERVER_ONLY);
        player.level().playSound(null, player, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1.1f);
        MagicFx.glyphs(player.level(), player.position().add(0, 1.1, 0), 8, 0.4, 0xE7C15C);
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.grimoire_written", craft.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    public static boolean split(ServerPlayer player, MagusData data) {
        MagicCrest crest = data.crest().orElse(null);
        if (crest == null) return fail(player, "message.fatemagecraft.no_crest");
        if (crest.tier() < SPLIT_MIN_TIER) return fail(player, "message.fatemagecraft.split_too_young", SPLIT_MIN_TIER);
        List<Identifier> half = new ArrayList<>(crest.storedCrafts().subList(0, crest.storedCrafts().size() / 2));
        MagicCrest branch = new MagicCrest(Math.max(1, crest.tier() / 2), crest.lineage() + " (branch)", half);
        data.setCrest(crest.withTier(crest.tier() - 1, 0));
        player.getInventory().placeItemBackInInventory(MagicCrestItem.of(branch), Prediction.SERVER_ONLY);
        player.hurtServer(player.level(), player.level().damageSources().magic(), 4f);
        ritualFx(player, 0xC21F35);
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.crest_split", branch.tier()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    // =====================================================================================
    // In the body
    // =====================================================================================

    /** Grafts a crest item onto {@code player}: rejection, then they become that lineage's heir. */
    public static void graft(ServerPlayer player, MagusData data, MagicCrest crest) {
        int ticks = rejectionTicks(crest, data.bloodline());
        data.setCrest(crest);
        data.setBloodline(crest.lineage());
        if (ticks > 0) reject(player, ticks, crest.storedCrafts().size() >= 4 ? 1 : 0);
        ritualFx(player, 0x3BE8A0);
    }

    /**
     * Rejection lasts (1 + stored formulae) × tier × 30 s, a quarter of that for your own family's
     * crest, and nothing for a crest that holds no magecraft.
     */
    public static int rejectionTicks(MagicCrest crest, String bloodline) {
        if (crest.storedCrafts().isEmpty()) return 0;
        int ticks = (1 + crest.storedCrafts().size()) * crest.tier() * 600;
        if (!bloodline.isEmpty() && crest.lineage().startsWith(bloodline)) ticks /= 4;
        return ticks;
    }

    private static void reject(ServerPlayer player, int ticks, int amplifier) {
        player.addEffect(new MobEffectInstance(ModEffects.CREST_REJECTION, ticks, amplifier, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Math.min(ticks, 2400), amplifier, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0, false, false, true));
    }

    /** Cooldown between preservations: 20 min at tier 1, 5 min at tier 10. */
    public static long preservationCooldown(MagicCrest crest) {
        return Math.max(6000, 24000 - (crest.tier() - 1) * 2000L);
    }

    /** Od the crest burns to keep its bearer alive: 40% of max at tier 1, 13% at tier 10. */
    public static float preservationCost(MagicCrest crest, MagusData data) {
        return data.odMax() * (0.43f - 0.03f * crest.tier());
    }

    /**
     * Called when the bearer would die. Returns true if the crest kept them alive (the caller
     * cancels the death).
     */
    public static boolean tryPreserve(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        MagicCrest crest = data.crest().orElse(null);
        if (crest == null) return false;
        long now = player.level().getGameTime();
        if (data.lastPreservation() != Long.MIN_VALUE && now - data.lastPreservation() < preservationCooldown(crest)) return false;
        float cost = preservationCost(crest, data);
        if (data.od() + data.mana() < cost) return false;
        float fromMana = Math.min(data.mana(), cost);
        data.setMana(data.mana() - fromMana);
        data.setOd(data.od() - (cost - fromMana));
        data.setLastPreservation(now);
        player.setHealth(Math.min(player.getMaxHealth(), 4f + crest.tier()));
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 2, false, false, true));
        ServerLevel level = player.level();
        level.playSound(null, player, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.4f);
        MagicFx.sparks(level, player.position().add(0, 1, 0), 40, 0.4, 0.7, 0.4, 0x3BE8A0);
        MagicFx.shockwave(level, player.position().add(0, 0.1, 0), 3f, 0x3BE8A0);
        player.sendOverlayMessage(Component.translatable("message.fatemagecraft.crest_preserved", crest.lineage()).withStyle(ChatFormatting.GREEN));
        MagusSync.sendNow(player);
        return true;
    }

    /** Casting a craft stored in the crest slowly refines it. */
    public static void onCast(ServerPlayer player, MagusData data, Identifier craft) {
        data.crest().filter(c -> c.stores(craft) && !c.isMaxTier()).ifPresent(c -> {
            MagicCrest refined = c.refined(REFINE_ON_CAST);
            data.setCrest(refined);
            if (refined.tier() > c.tier())
                player.sendOverlayMessage(Component.translatable("message.fatemagecraft.crest_tier_up", refined.tier()).withStyle(ChatFormatting.GOLD));
        });
    }

    // =====================================================================================
    // helpers
    // =====================================================================================

    private static int findSlot(ServerPlayer player, java.util.function.Predicate<ItemStack> test) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (test.test(inv.getItem(i))) return i;
        return -1;
    }

    private static void ritualFx(ServerPlayer player, int color) {
        ServerLevel level = player.level();
        level.playSound(null, player, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 0.7f);
        level.playSound(null, player, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.6f);
        MagicFx.glyphs(level, player.position().add(0, 1.0, 0), 14, 0.5, color);
        MagicFx.sparks(level, player.position().add(0, 1.0, 0), 20, 0.3, 0.6, 0.3, color);
    }

    private static boolean fail(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
        return false;
    }
}
