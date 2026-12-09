package com.fatemagecraft.witchcraft;

import com.fatemagecraft.field.WorkshopService;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.necromancy.DeathGround;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;

/**
 * Black Magic's sacrifice (TYPE-MOON wiki, "Black Magic"): a Magecraft System "that focuses on sacrifices",
 * which "require some form of sacrifice, usually of blood and flesh". Ayaka Sajyou was told to "perform a
 * ritual sacrifice every morning", and unable to kill the pigeons she "uses her own blood as a substitute";
 * Halri Vorzak likewise sacrifices "only their own flesh and blood". The danger: "sacrificing too many
 * people can cause a magus family to gradually decline if the thread of curses binding the family became
 * too thick".
 * <p>
 * The {@link Rite} is the day's sacrifice, made in the magus's own Workshop: the creature they look at
 * (an animal, or a person), or their own blood when they look at none. The first rite of each day fills the
 * store of {@link State#power} that the witch's crafts spend; every life taken ties knots into the
 * {@link State#knots curse thread}, which loosens with time, and a thread past {@link #THICK} weakens all the
 * magus's chants: the family declining. Own blood ties no knot.
 * <p>
 * Gap-fills: that the rite needs the Workshop, once a day; every number (power per offering, the store's
 * size, knots per life, how fast they loosen, how much a thick thread weakens); the decline shown as weaker
 * Mystery rather than a lost territory.
 */
public final class Sacrifice {
    private Sacrifice() {}

    public static final int MAX_POWER = 100;
    public static final int ANIMAL = 20, HUMAN = 60, BLOOD = 10;
    public static final float BLOOD_COST = 4f;
    public static final int HUMAN_KNOTS = 5;
    public static final int THICK = 10;
    public static final int LOOSEN_DAYS = 3;
    public static final float DECLINE = 0.05f, FLOOR = 0.5f;
    public static final double REACH = 4;
    private static final long DAY = 24000;
    private static final int BLOOD_RED = 0x8A0F1A;

    /**
     * A witch's sacrificial state.
     *
     * @param power     power stored by sacrifice, for the witch's crafts
     * @param lastRite  the day (game time / 24000) of the last rite that gave power; -1 for never
     * @param knots     knots in the curse thread as of {@code tiedOn}
     * @param tiedOn    the day the thread was last counted
     */
    public record State(int power, long lastRite, int knots, long tiedOn) {
        public static final State NONE = new State(0, -1, 0, 0);
        public static final MapCodec<State> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.optionalFieldOf("power", 0).forGetter(State::power),
                Codec.LONG.optionalFieldOf("last_rite", -1L).forGetter(State::lastRite),
                Codec.INT.optionalFieldOf("knots", 0).forGetter(State::knots),
                Codec.LONG.optionalFieldOf("tied_on", 0L).forGetter(State::tiedOn)
        ).apply(i, State::new));

        /** Knots left on {@code day}: one loosens every {@link #LOOSEN_DAYS} days. */
        public int knotsOn(long day) { return Math.max(0, knots - (int) ((day - tiedOn) / LOOSEN_DAYS)); }
    }

    private static long day(Player p) { return p.level().getGameTime() / DAY; }

    public static State state(Player p) { return p.getData(ModAttachments.WITCH); }

    public static int power(Player p) { return state(p).power(); }

    /** Knots in {@code p}'s curse thread now. */
    public static int thread(Player p) { return state(p).knotsOn(day(p)); }

    /** Takes {@code n} stored power for a witch's craft; false, taking nothing, if there is not enough. */
    public static boolean spend(Player p, int n) {
        State s = state(p);
        if (p.hasInfiniteMaterials()) return true;
        if (s.power() < n) return false;
        p.setData(ModAttachments.WITCH, new State(s.power() - n, s.lastRite(), s.knots(), s.tiedOn()));
        return true;
    }

    /** The family's decline: a thread past {@link #THICK} weakens every chant. */
    public static float mysteryFactor(Player p) {
        int over = thread(p) - THICK;
        return over <= 0 ? 1f : Math.max(FLOOR, 1f - DECLINE * over);
    }

    /** Records an offering worth {@code power} that took {@code knots} lives' worth of thread; returns the power gained. */
    public static int offer(Player p, int power, int knots) {
        State s = state(p);
        long today = day(p);
        int gained = s.lastRite() == today ? 0 : Math.min(power, MAX_POWER - s.power());
        p.setData(ModAttachments.WITCH, new State(s.power() + gained, gained > 0 || s.lastRite() != today ? today : s.lastRite(),
                s.knotsOn(today) + knots, today));
        return gained;
    }

    public static final class Rite extends SignatureCraft {
        public Rite() { super(null, null, 4f, 4f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (WorkshopService.inside(caster) == null) { say(caster, "message.fatemagecraft.sacrifice_no_workshop"); return; }
            LivingEntity victim = aimed(caster, REACH);
            int worth, knots;
            if (victim != null && DeathGround.human(victim)) {
                if (victim instanceof Player other && !caster.canHarmPlayer(other)) { say(caster, "message.fatemagecraft.sacrifice_refused"); return; }
                worth = HUMAN; knots = HUMAN_KNOTS;
            } else if (victim instanceof Animal) {
                worth = ANIMAL; knots = 1;
            } else if (victim == null) {
                if (caster.getHealth() <= BLOOD_COST) { say(caster, "message.fatemagecraft.sacrifice_too_weak"); return; }
                caster.hurtServer(level, level.damageSources().magic(), BLOOD_COST);
                worth = BLOOD; knots = 0;
            } else { say(caster, "message.fatemagecraft.sacrifice_unfit", victim.getDisplayName()); return; }

            if (victim != null) {
                victim.hurtServer(level, level.damageSources().indirectMagic(caster, caster), victim.getMaxHealth() * 10f);
                if (victim.isAlive()) { say(caster, "message.fatemagecraft.sacrifice_resisted", victim.getDisplayName()); return; }
            }
            int gained = offer(caster, worth, knots);
            var at = victim != null ? victim.position().add(0, 0.5, 0) : caster.position().add(0, 1, 0);
            MagicFx.curse(level, at, 30, 0.5, 0.03);
            MagicFx.motes(level, at, 16, 0.4, 0.02, BLOOD_RED);
            MagicFx.circle(caster, 40, BLOOD_RED, 6);
            level.playSound(null, caster.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 0.6f);
            caster.sendSystemMessage(Component.translatable(gained > 0 ? "message.fatemagecraft.sacrifice_accepted" : "message.fatemagecraft.sacrifice_again",
                    gained, power(caster), MAX_POWER).withStyle(ChatFormatting.DARK_RED));
            if (knots > 0 && thread(caster) > THICK)
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.sacrifice_thread", thread(caster)).withStyle(ChatFormatting.DARK_PURPLE));
        }

        private static void say(ServerPlayer p, String key, Object... args) {
            p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
        }
    }
}
