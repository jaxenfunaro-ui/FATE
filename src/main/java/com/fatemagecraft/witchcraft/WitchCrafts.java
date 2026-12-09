package com.fatemagecraft.witchcraft;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Witchcraft's own crafts (TYPE-MOON wiki, "Black Magic"), spending the power stored by {@link Sacrifice}.
 * <ul>
 *   <li>{@link RavenFeather}: "Ayaka Sajyou shoots magical bullets using ravens' feathers, which is a basic
 *       Witchcraft"; a feather is spent, no sacrifice.</li>
 *   <li>Beryl Gut's Witchcraft, "tailored towards using and manipulating 'life'": "hunting prey, concealment of
 *       oneself, lethal poison, malignacy of karma, amplification of pain, loan of misfortune":
 *       {@link HuntPrey}, {@link Concealment}, {@link LethalPoison}, {@link AmplifyPain},
 *       {@link LoanOfMisfortune}.</li>
 *   <li>The curse's flaw: "No matter how well you curse someone to death without exposing your actions, that
 *       curse will eventually rain down upon the curser on a whim": a curse may, some minutes later, come back
 *       on its caster, weaker ({@link #REBOUND_CHANCE}).</li>
 *   <li>{@link CurseReturn}, Halri Vorzak's way: those who "do not use deadly curses either and instead
 *       specialize in reflecting them". While it lasts the witch's curses and Gandr turn back on their caster.</li>
 * </ul>
 * Gap-fills: the feather standing in for a raven's (Minecraft has no ravens), what each curse does in game,
 * the loan as passing one's own ill luck to the victim, every cost, duration and chance; "malignacy of karma"
 * is left out (nothing in canon says what it does).
 */
public final class WitchCrafts {
    private WitchCrafts() {}

    public static final double RANGE = 24;
    public static final float PAIN = 1.5f;
    public static final float REBOUND_CHANCE = 0.25f;
    public static final int REBOUND_MIN = 1200, REBOUND_SPREAD = 4800;
    private static final int CURSE_COLOR = 0x4A1030;

    private static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    private static MobEffectInstance hidden(Holder<MobEffect> e, int ticks, int amp) {
        return new MobEffectInstance(e, ticks, amp, false, false, true);
    }

    // ---- Ayaka's raven feathers ---------------------------------------------------------------

    public static final class RavenFeather extends SignatureCraft {
        public RavenFeather() { super(null, null, 6f, 6f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!caster.hasInfiniteMaterials()) {
                int slot = caster.getInventory().findSlotMatchingItem(Items.FEATHER.getDefaultInstance());
                if (slot < 0) { say(caster, "message.fatemagecraft.raven_feather_none"); return; }
                caster.getInventory().getItem(slot).shrink(1);
            }
            var end = aimEnd(caster, RANGE);
            LivingEntity target = aimed(caster, RANGE);
            MagicFx.stream(level, MagicFx.mote(0x20202A), caster.getEyePosition(), target != null ? target.getEyePosition() : end, 2);
            level.playSound(null, caster.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1f, 1.6f);
            if (target == null) return;
            target.hurtServer(level, level.damageSources().indirectMagic(caster, caster), 5f * mystery);
            MagicFx.curse(level, target.getEyePosition(), 10, 0.2, 0.03);
        }
    }

    // ---- curses -------------------------------------------------------------------------------

    /** A curse on a creature looked at, paid from sacrificial power. */
    public abstract static class WitchCurse extends SignatureCraft {
        private final int power;

        protected WitchCurse(float cost, int power) {
            super(null, null, cost, cost, Target.AIMED);
            this.power = power;
        }

        public int power() { return power; }

        /** What the curse does to {@code victim}; {@code strength} is the Mystery, less on a rebound. */
        public abstract void afflict(@Nullable ServerPlayer curser, LivingEntity victim, float strength);

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            LivingEntity target = aimed(caster, RANGE);
            if (target == null) { say(caster, "message.fatemagecraft.witch_curse_none"); return; }
            if (!Sacrifice.spend(caster, power)) { say(caster, "message.fatemagecraft.witch_curse_power", power, Sacrifice.power(caster)); return; }
            MagicFx.stream(level, MagicFx.mote(CURSE_COLOR), caster.getEyePosition(), target.getEyePosition(), 1);
            LivingEntity victim = returned(target, caster);
            afflict(caster, victim, mystery);
            MagicFx.curse(level, victim.getBoundingBox().getCenter(), 20, 0.4, 0.03);
            level.playSound(null, victim.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.PLAYERS, 0.8f, 0.7f);
            if (victim == caster) say(caster, "message.fatemagecraft.curse_returned_on_you", target.getDisplayName());
            else if (level.getRandom().nextFloat() < REBOUND_CHANCE)
                owe(caster, this, mystery * 0.5f, level.getGameTime() + REBOUND_MIN + level.getRandom().nextInt(REBOUND_SPREAD));
        }
    }

    public static final class HuntPrey extends WitchCurse {
        public HuntPrey() { super(6f, 5); }

        @Override
        public void afflict(@Nullable ServerPlayer curser, LivingEntity victim, float s) {
            victim.addEffect(hidden(MobEffects.GLOWING, (int) (1200 * s), 0));   // the prey cannot hide
            victim.addEffect(hidden(MobEffects.SLOWNESS, (int) (200 * s), 0));
            if (curser != null && curser != victim) curser.addEffect(hidden(MobEffects.SPEED, (int) (600 * s), 0));
        }
    }

    public static final class LethalPoison extends WitchCurse {
        public LethalPoison() { super(12f, 15); }

        @Override
        public void afflict(@Nullable ServerPlayer curser, LivingEntity victim, float s) {
            victim.addEffect(hidden(MobEffects.WITHER, (int) (200 * s), s >= 1f ? 1 : 0));   // withering kills, where poison stops short
            victim.addEffect(hidden(MobEffects.POISON, (int) (200 * s), 1));
        }
    }

    public static final class AmplifyPain extends WitchCurse {
        public AmplifyPain() { super(8f, 10); }

        @Override
        public void afflict(@Nullable ServerPlayer curser, LivingEntity victim, float s) {
            victim.addEffect(hidden(ModEffects.AMPLIFIED_PAIN, (int) (600 * s), 0));
        }
    }

    /** Amplified pain: every hurt is {@link #PAIN} times as hard. */
    public static float painFactor(LivingEntity victim) {
        return victim.hasEffect(ModEffects.AMPLIFIED_PAIN) ? PAIN : 1f;
    }

    public static final class LoanOfMisfortune extends WitchCurse {
        public LoanOfMisfortune() { super(8f, 10); }

        @Override
        public void afflict(@Nullable ServerPlayer curser, LivingEntity victim, float s) {
            if (curser != null && curser != victim) {   // the loan: the curser's own ill luck goes with it
                curser.removeEffect(ModEffects.MISFORTUNE);
                curser.removeEffect(MobEffects.UNLUCK);
                curser.removeEffect(MobEffects.BAD_OMEN);
            }
            victim.addEffect(hidden(ModEffects.MISFORTUNE, (int) (600 * s), 0));
            victim.addEffect(hidden(MobEffects.UNLUCK, (int) (1200 * s), 1));
        }
    }

    public static final class Concealment extends SignatureCraft {
        public Concealment() { super(null, null, 8f, 8f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!Sacrifice.spend(caster, 5)) { say(caster, "message.fatemagecraft.witch_curse_power", 5, Sacrifice.power(caster)); return; }
            caster.addEffect(hidden(MobEffects.INVISIBILITY, (int) (1200 * mystery), 0));
            for (Mob m : level.getEntitiesOfClass(Mob.class, caster.getBoundingBox().inflate(32), m -> m.getTarget() == caster))
                m.setTarget(null);   // the hunter loses sight of you
            MagicFx.curse(level, caster.position().add(0, 1, 0), 24, 0.5, 0.02);
            level.playSound(null, caster.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 0.8f);
        }
    }

    // ---- Halri's reflection -------------------------------------------------------------------

    public static final class CurseReturn extends SignatureCraft {
        public CurseReturn() { super(null, null, 15f, 15f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            caster.addEffect(new MobEffectInstance(ModEffects.CURSE_RETURN, (int) (1200 * mystery), 0, false, false, true));
            MagicFx.circle(caster, 40, 0xC8B0E8, 8);
            level.playSound(null, caster.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.7f);
        }
    }

    /** Who a curse aimed at {@code target} by {@code curser} really strikes: the curser, if the target reflects curses. */
    public static LivingEntity returned(LivingEntity target, @Nullable Entity curser) {
        if (curser instanceof LivingEntity c && c != target && target.hasEffect(ModEffects.CURSE_RETURN)) {
            if (target.level() instanceof ServerLevel level) MagicFx.motes(level, target.getEyePosition(), 16, 0.5, 0.05, 0xC8B0E8);
            return c;
        }
        return target;
    }

    // ---- the curse rains down on the curser ---------------------------------------------------

    private record Debt(UUID curser, WitchCurse curse, float strength, long at) {}

    // shortcut: owed rebounds live in memory; a restart forgives them
    private static final List<Debt> DEBTS = new CopyOnWriteArrayList<>();

    /** A curse that will come back on {@code curser} at game time {@code at}. */
    public static void owe(ServerPlayer curser, WitchCurse curse, float strength, long at) {
        DEBTS.add(new Debt(curser.getUUID(), curse, strength, at));
    }

    public static int owed(ServerPlayer curser) {
        return (int) DEBTS.stream().filter(d -> d.curser.equals(curser.getUUID())).count();
    }

    /** Pays the debts due by {@code now}; called every second. */
    public static void repay(net.minecraft.server.MinecraftServer server, long now) {
        for (Debt d : DEBTS) {
            if (d.at > now) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(d.curser);
            if (p == null) continue;   // waits until they are back
            DEBTS.remove(d);
            d.curse.afflict(null, p, d.strength);
            MagicFx.curse(p.level(), p.getBoundingBox().getCenter(), 24, 0.5, 0.04);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.curse_rebound", d.curse.displayName()).withStyle(ChatFormatting.DARK_PURPLE));
        }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            var server = event.getServer();
            if (server.getTickCount() % 20 == 0 && !DEBTS.isEmpty()) repay(server, server.overworld().getGameTime());
        }
    }
}
