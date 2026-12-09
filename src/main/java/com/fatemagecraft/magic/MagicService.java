package com.fatemagecraft.magic;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.emiya.Avalon;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Optional;

/**
 * The rules every True Magic shares. TYPE-MOON wiki ("Magic", "Aoko Aozaki", "Avalon"):
 * <ul>
 *   <li>Using Magic is a crime against humanity and the planet, so the Counter Force strikes back:
 *       it hurled lightning at Aoko the first time she used the Fifth. She lived through it.</li>
 *   <li>A Magic does not die with its Magician: it passes to an heir (Aoko inherited the Fifth).</li>
 *   <li>Avalon blocks all five Magics: a body with Avalon sealed in it, or released round it, cannot be touched by one.</li>
 * </ul>
 * Gap-fills: one Magician to a Magic and one Magic to a Magician; the lightning's damage (it leaves
 * at least 1 health, since Aoko survived); a Magic with no heir going back to the Root, to be reached
 * again. How a Magic is gained (heir questlines, the Root ritual) comes in a later step.
 */
public final class MagicService {
    private MagicService() {}

    /** The Counter Force's lightning. */
    public static final float COUNTER_FORCE_DAMAGE = 14f;
    private static final int BOLT = 0xDDE6FF;

    private static ServerLevel overworld(MinecraftServer s) { return s.overworld(); }

    public static Magicians magicians(MinecraftServer s) { return overworld(s).getData(ModAttachments.MAGICIANS); }

    private static void set(MinecraftServer s, Magicians m) { overworld(s).setData(ModAttachments.MAGICIANS, m); }

    /** The Magic this player holds, if any. */
    public static Optional<TrueMagic> magicOf(ServerPlayer p) {
        return magicians(p.level().getServer()).heldBy(p.getUUID());
    }

    /** Makes {@code p} the Magician of {@code m}; false if someone holds it or {@code p} already holds one. */
    public static boolean grant(ServerPlayer p, TrueMagic m) { return grant(p, m, false); }

    /** As {@link #grant(ServerPlayer, TrueMagic)}; {@code twisted}: granted by a tainted Grail (see {@link Magicians.Magician#twisted}). */
    public static boolean grant(ServerPlayer p, TrueMagic m, boolean twisted) {
        MinecraftServer s = p.level().getServer();
        Magicians all = magicians(s);
        if (all.of(m).isPresent() || all.heldBy(p.getUUID()).isPresent()) return false;
        set(s, all.with(m, new Magicians.Magician(p.getUUID(), Optional.empty(), false, twisted)));
        teach(p, m);
        MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 4f, m.color);
        MagicFx.glyphs(p.level(), p.position().add(0, 1, 0), 30, 0.8, m.color);
        p.level().playSound(null, p, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.6f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.magic_granted", m.title()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** The workings a Magic brings with it, cast like any craft. */
    public static java.util.List<net.minecraft.resources.Identifier> crafts(TrueMagic m) {
        return switch (m) {
            case SECOND -> java.util.List.of(com.fatemagecraft.registry.ModMagecraft.PARALLEL_TRANSFER.getId(),
                    com.fatemagecraft.registry.ModMagecraft.OBSERVATION_ROOM.getId());
            case FIRST -> java.util.List.of(com.fatemagecraft.registry.ModMagecraft.DENIAL_OF_NOTHINGNESS.getId());
            case THIRD -> java.util.List.of(com.fatemagecraft.registry.ModMagecraft.DRESS_OF_HEAVEN.getId(),
                    com.fatemagecraft.registry.ModMagecraft.SOUL_MATERIALIZATION.getId());
            case FIFTH -> java.util.stream.Stream.of(com.fatemagecraft.registry.ModMagecraft.BULLET_SNAP, com.fatemagecraft.registry.ModMagecraft.BULLET_DRAW,
                    com.fatemagecraft.registry.ModMagecraft.STARMINE, com.fatemagecraft.registry.ModMagecraft.REDSHIFT,
                    com.fatemagecraft.registry.ModMagecraft.RETROGRADE_CANAL).map(h -> h.getId()).toList();
            default -> java.util.List.of();
        };
    }

    private static void teach(ServerPlayer p, TrueMagic m) {
        var d = ModAttachments.get(p);
        crafts(m).forEach(d::learn);
    }

    /** The Magician names who inherits their Magic; false if {@code magician} holds none or names themself. */
    public static boolean nameHeir(ServerPlayer magician, ServerPlayer heir) {
        MinecraftServer s = magician.level().getServer();
        Magicians all = magicians(s);
        Optional<TrueMagic> m = all.heldBy(magician.getUUID());
        if (m.isEmpty() || heir.getUUID().equals(magician.getUUID())) return false;
        Magicians.Magician cur = all.of(m.get()).orElseThrow();
        set(s, all.with(m.get(), new Magicians.Magician(cur.holder(), Optional.of(heir.getUUID()), cur.answered(), cur.twisted())));
        magician.sendSystemMessage(Component.translatable("message.fatemagecraft.magic_heir_named", heir.getDisplayName(), m.get().title()));
        heir.sendSystemMessage(Component.translatable("message.fatemagecraft.magic_heir_chosen", magician.getDisplayName(), m.get().title()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /**
     * Every use of a Magic goes through here first. False if {@code p} is not its Magician or
     * {@code target} (nullable) has Avalon sealed inside. The first use brings the Counter Force.
     */
    public static boolean use(ServerPlayer p, TrueMagic m, LivingEntity target) {
        MinecraftServer s = p.level().getServer();
        Magicians all = magicians(s);
        Optional<Magicians.Magician> who = all.of(m).filter(w -> w.holder().equals(p.getUUID()));
        if (who.isEmpty()) return false;
        if (target != null && Avalon.shields(target)) {
            MagicFx.shockwave(p.level(), target.position().add(0, 1, 0), 1.5f, 0xF2D675);
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.magic_avalon").withStyle(ChatFormatting.GOLD));
            return false;
        }
        if (!who.get().answered()) {
            set(s, all.with(m, new Magicians.Magician(p.getUUID(), who.get().heir(), true, who.get().twisted())));
            counterForce(p);
        }
        return true;
    }

    /** The world's answer: a bolt out of the sky that leaves the Magician at no less than 1 health. */
    static void counterForce(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 at = p.position();
        MagicFx.stream(level, MagicFx.mote(BOLT), at.add(0, 30, 0), at.add(0, 1, 0), 3);
        MagicFx.sparks(level, at.add(0, 1, 0), 60, 0.4, 1, 0.4, BOLT);
        MagicFx.shockwave(level, at.add(0, 0.1, 0), 5f, BOLT);
        level.playSound(null, p, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 2f, 0.8f);
        level.playSound(null, p, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 1.5f, 1f);
        p.hurtServer(level, level.damageSources().lightningBolt(), Math.min(COUNTER_FORCE_DAMAGE, p.getHealth() - 1));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.counter_force").withStyle(ChatFormatting.DARK_RED));
    }

    /** The Magician died: the Magic passes to the heir, or goes back to the Root. Public for tests. */
    public static void pass(ServerPlayer dead) {
        MinecraftServer s = dead.level().getServer();
        Magicians all = magicians(s);
        Optional<TrueMagic> m = all.heldBy(dead.getUUID());
        if (m.isEmpty()) return;
        Optional<java.util.UUID> heir = all.of(m.get()).orElseThrow().heir();
        // The heir may not already hold a Magic of their own.
        if (heir.isPresent() && all.heldBy(heir.get()).isEmpty()) {
            set(s, all.with(m.get(), new Magicians.Magician(heir.get(), Optional.empty(), false)));
            ServerPlayer h = s.getPlayerList().getPlayer(heir.get());
            if (h != null) teach(h, m.get());
            if (h != null) h.sendSystemMessage(Component.translatable("message.fatemagecraft.magic_inherited", m.get().title()).withStyle(ChatFormatting.GOLD));
        } else {
            set(s, all.without(m.get()));
        }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        /** An heir who was away when the Magic passed learns its workings on coming back. */
        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) magicOf(p).ifPresent(m -> teach(p, m));
        }

        /** Cloned after a real death (Avalon's revive cancels the death, so it never gets here). */
        @SubscribeEvent
        public static void onClone(PlayerEvent.Clone event) {
            if (event.isWasDeath() && event.getOriginal() instanceof ServerPlayer dead) pass(dead);
        }
    }
}
