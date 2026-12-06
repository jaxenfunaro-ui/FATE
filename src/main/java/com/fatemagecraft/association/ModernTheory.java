package com.fatemagecraft.association;

import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modern Magecraft Theory, Lord El-Melloi II's department (TYPE-MOON wiki, "Waver Velvet"). He "could be
 * called an 'investigator of Magecraft' ... by understanding Magecraft, all he is doing is destroying it.
 * For example, he only witnessed Luvia's Gandr once and he easily deciphered the Edelfelt's Magecraft",
 * and he copies other magi's research and files the patents himself. His true talent is as a lecturer:
 * "all of his graduates have achieved no less than the rank of 'Brand' and 'Pride' within a decade".
 * <ul>
 *   <li>{@link Decipher}: a magus seen casting a craft in the last {@link #SEEN_FOR} ticks gives it up; the
 *       decipherer learns it, and for {@link #DISMANTLED_FOR} ticks that magus's magic is
 *       {@link #DISMANTLE half} as strong against them, understood and so undone.</li>
 *   <li>{@link #taught}: a magus studying a grimoire near a member of Modern Magecraft Theory learns
 *       {@link #TEACHING} times as fast.</li>
 * </ul>
 * Gap-fills: how long a cast stays in mind, that deciphering teaches the craft outright, the halving and how
 * long it lasts, the teaching's reach and speed. The True Magics' workings cannot be deciphered.
 */
public final class ModernTheory {
    private ModernTheory() {}

    public static final long SEEN_FOR = 1200;
    public static final long DISMANTLED_FOR = 12000;
    public static final float DISMANTLE = 0.5f;
    public static final float TEACHING = 1.5f;
    public static final double CLASSROOM = 16;

    private record Seen(Identifier craft, long at) {}

    // shortcut: what was seen cast and who is deciphered live in memory; a restart forgets them
    private static final Map<UUID, Seen> SEEN = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<UUID, Long>> DECIPHERED = new ConcurrentHashMap<>();

    /** A magus (player or not) casts a craft where it can be seen. */
    public static void witness(Entity caster, Identifier craft) {
        SEEN.put(caster.getUUID(), new Seen(craft, caster.level().getGameTime()));
    }

    private static boolean decipherable(Magecraft m) {
        return !m.getClass().getName().startsWith("com.fatemagecraft.magic.");   // a Magic is no craft to copy
    }

    /** Deciphers what {@code target} last cast: {@code reader} learns it and sees through their magic. Returns the craft, or null. */
    public static Magecraft decipher(ServerPlayer reader, LivingEntity target) {
        Seen s = SEEN.get(target.getUUID());
        long now = reader.level().getGameTime();
        if (s == null || now - s.at > SEEN_FOR) return null;
        Magecraft m = ModMagecraft.get(s.craft);
        if (m == null || !decipherable(m)) return null;
        MagusData d = ModAttachments.get(reader);
        if (!d.knows(m.id())) {
            d.learn(m.id());
            MagusSync.sendNow(reader);
        }
        DECIPHERED.computeIfAbsent(reader.getUUID(), k -> new ConcurrentHashMap<>()).put(target.getUUID(), now + DISMANTLED_FOR);
        return m;
    }

    /** What share of a deciphered magus's magic reaches the one who deciphered it. */
    public static float dismantleFactor(LivingEntity victim, DamageSource src) {
        Map<UUID, Long> seen = DECIPHERED.get(victim.getUUID());
        if (seen == null || src.getEntity() == null || !src.is(DamageTypeTags.WITCH_RESISTANT_TO)) return 1f;
        Long until = seen.get(src.getEntity().getUUID());
        return until != null && until > victim.level().getGameTime() ? DISMANTLE : 1f;
    }

    /** Whether a lecturer of Modern Magecraft Theory is near enough to teach {@code student}. */
    public static boolean taught(ServerPlayer student) {
        for (ServerPlayer p : student.level().players())
            if (p != student && p.distanceToSqr(student) <= CLASSROOM * CLASSROOM && Department.of(p) == Department.MODERN_MAGECRAFT_THEORY) return true;
        return false;
    }

    public static final class Decipher extends SignatureCraft {
        public static final double RANGE = 32;

        public Decipher() { super(null, null, 12f, 12f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            LivingEntity target = aimed(caster, RANGE);
            if (target == null) { say(caster, "message.fatemagecraft.decipher_none"); return; }
            Magecraft m = decipher(caster, target);
            if (m == null) { say(caster, "message.fatemagecraft.decipher_unseen", target.getDisplayName()); return; }
            MagicFx.stream(level, MagicFx.mote(0xE8D8A8), caster.getEyePosition(), target.getEyePosition(), 1);
            MagicFx.glyphs(level, target.getBoundingBox().getCenter(), 10, 0.5, 0xE8D8A8);
            level.playSound(null, caster.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.decipher_done",
                    m.displayName(), target.getDisplayName()).withStyle(ChatFormatting.GOLD));
        }

        private static void say(ServerPlayer p, String key, Object... args) {
            p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
        }
    }
}
