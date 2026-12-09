package com.fatemagecraft.association;

import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.projection.ProjectionRegistry;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.List;

/**
 * Advancing through the Clock Tower's ranks (TYPE-MOON wiki, "Clock Tower magus rankings"): "Magi
 * can advance ranks through growth, accompanied by an official ceremony". Canon cues used here:
 * Cause requires having "created some sort of Magecraft and stabilized it" (a formula engraved
 * into a crest, or a patent); Pride's ceremony "is themed around death and rebirth"; Brand
 * is where "most of the Lords of the Clock Tower peak"; Grand is "the peak of what a magus can
 * reach". Fes is "an honorary title for ... awe inspiring unusual abilities outside of the purview
 * of ordinary magi". Color Ranks: "Red, Blue and Yellow ... are the highest rank. Combined colors of
 * Orange, Purple, Green, and Black ... are of lesser importance".
 *
 * <p>Gap-fills: every number in {@link #REQUIREMENTS}; Fes for a Reality Marble or Mystic Eyes of
 * Gold rank or above; a lesser Color at Brand and a primary one at Grand, whichever lies nearest
 * the colour of the magus's first Element (the colour the Invitation read in their soul).
 */
public final class Promotion {
    private Promotion() {}

    /** What each rank asks: crafts known, crest tier, circuit quality. */
    public record Requirement(int crafts, int crestTier, float quality, boolean formula, boolean fes) {}

    public static final Requirement[] REQUIREMENTS = {
            null, null,                                       // OUTSIDER, FRAME: the Invitation
            new Requirement(4, 0, 0f, false, false),          // COUNT
            new Requirement(6, 1, 0f, true, false),           // CAUSE: a formula of one's own
            new Requirement(8, 3, 0f, false, false),          // PRIDE, then the ceremony
            new Requirement(10, 6, 2.0f, false, false),       // BRAND
            new Requirement(12, MagicCrest.MAX_TIER, 2.5f, false, true)   // GRAND
    };
    /** How long the Pride ceremony's death lasts before the rebirth. */
    public static final int REBIRTH_TICKS = 100;

    private static final String[] PRIMARY = {"red", "blue", "yellow"}, LESSER = {"orange", "purple", "green", "black"};
    private static final int[][] RGB = {{0xE0, 0x30, 0x30}, {0x30, 0x60, 0xE0}, {0xF0, 0xD0, 0x30},
            {0xF0, 0x90, 0x30}, {0x90, 0x40, 0xC0}, {0x40, 0xB0, 0x50}, {0x20, 0x20, 0x24}};

    public static boolean worthyOfFes(ServerPlayer p) {
        MagusData d = ModAttachments.get(p);
        if (d.knows(ProjectionRegistry.UBW_CRAFT.get().id())) return true;
        var eye = p.getData(ModAttachments.EYES).eye();
        return eye.getItem() instanceof MysticEyeItem item && item.type().rank().ordinal() >= MysticEyeType.Rank.GOLD.ordinal();
    }

    /** The unmet parts of a rank's requirement, empty when it is met. */
    public static List<Component> missing(ServerPlayer p, MagusRank rank) {
        Requirement r = REQUIREMENTS[rank.ordinal()];
        MagusData d = ModAttachments.get(p);
        List<Component> out = new ArrayList<>();
        if (d.knownCrafts().size() < r.crafts())
            out.add(Component.translatable("promotion.fatemagecraft.crafts", r.crafts(), d.knownCrafts().size()));
        int tier = d.crest().map(MagicCrest::tier).orElse(0);
        if (tier < r.crestTier()) out.add(Component.translatable("promotion.fatemagecraft.crest", r.crestTier(), tier));
        if (r.formula() && d.crest().map(c -> c.storedCrafts().isEmpty()).orElse(true) && Patents.held(p).isEmpty())
            out.add(Component.translatable("promotion.fatemagecraft.formula"));
        if (d.circuitQuality() < r.quality())
            out.add(Component.translatable("promotion.fatemagecraft.quality", String.format("%.1f", r.quality()), String.format("%.1f", d.circuitQuality())));
        if (r.fes() && !Admission.state(p).fes()) out.add(Component.translatable("promotion.fatemagecraft.fes"));
        return out;
    }

    /** The clerk's review: grants Fes if earned, then the next rank if every requirement is met. */
    public static void review(ServerPlayer p) {
        AssociationState s = Admission.state(p);
        if (s.rebirth() > 0) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.ceremony_under_way").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!s.fes() && worthyOfFes(p)) {
            s = s.withFes();
            p.setData(ModAttachments.ASSOCIATION, s);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.fes_granted").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        Patents.collect(p);
        Bounties.turnIn(p);
        com.fatemagecraft.witchcraft.Herbalism.sell(p);
        AlbionTomb.offer(p);
        Patents.offer(p);
        MagusRank current = s.magusRank();
        p.sendSystemMessage(Component.translatable(s.fes() ? "message.fatemagecraft.standing_fes" : "message.fatemagecraft.standing",
                Component.translatable(current.translationKey())).withStyle(ChatFormatting.GOLD));
        if (current == MagusRank.GRAND) return;
        MagusRank next = MagusRank.of(current.ordinal() + 1);
        List<Component> gaps = missing(p, next);
        if (!gaps.isEmpty()) {
            MutableComponent list = Component.empty();
            for (int i = 0; i < gaps.size(); i++) list.append(i == 0 ? Component.empty() : Component.literal("; ")).append(gaps.get(i));
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.promotion_needs",
                    Component.translatable(next.translationKey()), list).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (next == MagusRank.PRIDE) beginCeremony(p);
        else promote(p, next);
    }

    /** Pride's death and rebirth: the magus is struck to the edge of death and lies in darkness. */
    public static void beginCeremony(ServerPlayer p) {
        p.setData(ModAttachments.ASSOCIATION, Admission.state(p).withRebirth(p.level().getGameTime() + REBIRTH_TICKS));
        p.setHealth(1f);
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, REBIRTH_TICKS + 20, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, REBIRTH_TICKS, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, REBIRTH_TICKS, 4, false, false));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1f, 0.5f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.ceremony_death").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Called every so often: completes a ceremony whose time has come. */
    public static void tick(ServerPlayer p) {
        AssociationState s = Admission.state(p);
        if (s.rebirth() == 0 || p.level().getGameTime() < s.rebirth()) return;
        p.setData(ModAttachments.ASSOCIATION, s.withRebirth(0));
        p.setHealth(p.getMaxHealth());
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        com.fatemagecraft.vfx.MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 4f, 0xF2F0FA);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.ceremony_rebirth").withStyle(ChatFormatting.AQUA));
        promote(p, MagusRank.PRIDE);
    }

    public static void promote(ServerPlayer p, MagusRank rank) {
        AssociationState s = Admission.state(p).withRank(rank);
        String title = rank == MagusRank.GRAND ? color(p, PRIMARY, 0) : rank == MagusRank.BRAND && s.color().isEmpty() ? color(p, LESSER, 3) : null;
        if (title != null) s = s.withColor(title);
        p.setData(ModAttachments.ASSOCIATION, s);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1f, 1f);
        com.fatemagecraft.vfx.MagicFx.glyphs(p.level(), p.position().add(0, 1.2, 0), 24, 0.9, 0xE7C15C);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.promoted", Component.translatable(rank.translationKey()))
                .withStyle(ChatFormatting.GOLD));
        // TYPE-MOON wiki ("First Magic"): "For Clock Tower magi of Cause rank and above, they are told of
        // a Magician named Yumina and the true nature of the First Magic" (True Magics step 6).
        if (rank == MagusRank.CAUSE) p.sendSystemMessage(Component.translatable("message.fatemagecraft.yumina_told").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (title != null) p.sendSystemMessage(Component.translatable("message.fatemagecraft.color_granted",
                Component.translatable("color_rank.fatemagecraft." + title)).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** The title among `names` (whose colours start at RGB[offset]) nearest the first Element's colour. */
    static String color(ServerPlayer p, String[] names, int offset) {
        var elements = ModAttachments.get(p).elements();
        int c = elements.isEmpty() ? 0x808080 : elements.stream().sorted().findFirst().map(Element::color).orElse(0x808080);
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < names.length; i++) {
            int[] t = RGB[offset + i];
            double dd = Math.pow(r - t[0], 2) + Math.pow(g - t[1], 2) + Math.pow(b - t[2], 2);
            if (dd < bestD) { bestD = dd; best = i; }
        }
        return names[best];
    }
}
