package com.fatemagecraft.association;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Optional;

/**
 * Joining the Clock Tower (TYPE-MOON wiki, "Clock Tower"): "Admission of new members involves exams
 * to test one's knowledge of magecraft, but it is possible to bypass this ... through letters of
 * recommendation or the successor of a distinct lineage of magi, having outstanding talent". Those
 * accepted "receive a Color Card Invitation, a ceremony to check their qualifications, the color of
 * their souls, and to register them". The thresholds below are a gap-fill.
 */
public final class Admission {
    private Admission() {}

    /** The exam: crafts a candidate must know. */
    public static final int EXAM_CRAFTS = 3;
    /** Outstanding talent: circuit quality, out of 0.5 to 3. */
    public static final float TALENT_QUALITY = 2.0f;

    public enum Route { LINEAGE, TALENT, EXAM }

    public static AssociationState state(ServerPlayer p) {
        return p.getData(ModAttachments.ASSOCIATION);
    }

    /** How this magus would be admitted, best route first; empty if they would not be. */
    public static Optional<Route> route(MagusData d) {
        if (!d.isAwakened()) return Optional.empty();
        if (d.crest().isPresent()) return Optional.of(Route.LINEAGE);
        if (d.circuitQuality() >= TALENT_QUALITY) return Optional.of(Route.TALENT);
        if (d.knownCrafts().size() >= EXAM_CRAFTS) return Optional.of(Route.EXAM);
        return Optional.empty();
    }

    /** The Color Card Invitation: registers a qualified outsider as a Frame. Returns whether they were admitted. */
    public static boolean invite(ServerPlayer p) {
        if (state(p).member()) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.already_registered",
                    Component.translatable(state(p).magusRank().translationKey())).withStyle(ChatFormatting.GRAY));
            return false;
        }
        MagusData d = ModAttachments.get(p);
        var route = route(d);
        if (route.isEmpty()) {
            p.sendSystemMessage(Component.translatable(d.isAwakened() ? "message.fatemagecraft.admission_refused"
                    : "message.fatemagecraft.admission_not_magus", EXAM_CRAFTS).withStyle(ChatFormatting.RED));
            return false;
        }
        p.setData(ModAttachments.ASSOCIATION, new AssociationState(MagusRank.FRAME.ordinal(), p.level().getGameTime()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8f, 1.2f);
        int soul = d.elements().stream().sorted().findFirst().map(com.fatemagecraft.magus.Element::color).orElse(0xE7C15C);
        com.fatemagecraft.vfx.MagicFx.glyphs(p.level(), p.position().add(0, 1.2, 0), 18, 0.7, soul);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.admitted." + route.get().name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(soulColor(d));
        return true;
    }

    /** What the ceremony reads of a soul: its Elements, each in its colour, and its Origin. */
    public static Component soulColor(MagusData d) {
        MutableComponent elements = Component.empty();
        boolean first = true;
        for (Element e : d.elements()) {
            if (!first) elements.append(", ");
            elements.append(Component.translatable(e.translationKey()).withStyle(s -> s.withColor(TextColor.fromRgb(e.color()))));
            first = false;
        }
        Origin o = d.origin();
        return Component.translatable("message.fatemagecraft.soul_color", elements, Component.translatable(o.translationKey()))
                .withStyle(ChatFormatting.GRAY);
    }
}
