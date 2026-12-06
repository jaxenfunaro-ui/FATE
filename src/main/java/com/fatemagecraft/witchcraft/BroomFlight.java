package com.fatemagecraft.witchcraft;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.association.Patents;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Broom flight (TYPE-MOON wiki, "Black Magic", from the TYPE-MOON Fes. Q&amp;A): "the broom is an item that enables
 * hovering, and the source of propulsion varies depending on the magi"; "gravity can be reduced to about 1/6 of
 * normal by using an ointment of witches"; then "the Jet Method that achieves maximum air speed transiently, and the
 * low-cost Ether Sail method", and Touko Aozaki's patented Anchor Attraction Ascension, "Touko Travel": "planting a
 * magical anchor at the destination, that will pull the magus toward it, like being pulled by a retracting elastic
 * band. It utilizes the user's magical energy as fuel." Touko: "even I can't fly without a broom".
 * <p>
 * Holding a broom with open circuits, a magus hovers: they sink slowly, or hold their height under the ointment, and
 * sneak to come down. The three crafts give the propulsion.
 * <p>
 * Gap-fills: that anyone (not only women) can hover, the open circuits, the sink rate, every speed, cost and range,
 * Ether Sail as a steady glide along the gaze, Touko's patent held in her name from the start and a royalty of
 * {@link #ROYALTY} emerald per flight.
 */
public final class BroomFlight {
    private BroomFlight() {}

    public static final double SINK = -0.04, DESCEND = -0.3, JET_SPEED = 2.4, SAIL_SPEED = 0.6,
            RANGE = 96, PULL = 0.06, MAX_PULL = 1.6, ARRIVED = 2.5, BUFFET = 0.5;
    public static final int SAIL_TICKS = 600, FUEL = 2, ROYALTY = 1;
    public static final String TOUKO_TRAVEL = FateMagecraft.MOD_ID + ":touko_travel";
    public static final UUID TOUKO = UUID.nameUUIDFromBytes("Touko Aozaki".getBytes(StandardCharsets.UTF_8));
    private static final int SAIL_COLOR = 0xA8D8FF, ANCHOR_COLOR = 0xFF8A3D;

    public enum Mode { SAIL, ANCHOR }

    public record Flight(Mode mode, Vec3 anchor, long until) {}

    // shortcut: flights live in memory; a restart drops the sail or the anchor (the hover stays)
    private static final Map<UUID, Flight> FLIGHTS = new ConcurrentHashMap<>();

    public static boolean onBroom(Player p) {
        return p.getMainHandItem().is(ModItems.BROOM.get()) || p.getOffhandItem().is(ModItems.BROOM.get());
    }

    public static @Nullable Flight flight(ServerPlayer p) {
        return FLIGHTS.get(p.getUUID());
    }

    public static void land(ServerPlayer p) {
        FLIGHTS.remove(p.getUUID());
    }

    private static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    private static void move(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    private static boolean mounted(ServerPlayer p) {
        if (onBroom(p)) return true;
        say(p, "message.fatemagecraft.broom_none");
        return false;
    }

    /** One tick of flight: the hover, then the sail's or the anchor's pull. */
    public static void tick(ServerPlayer p) {
        Flight f = FLIGHTS.get(p.getUUID());
        if (!onBroom(p) || !ModAttachments.get(p).circuitsActive()) { if (f != null) land(p); return; }
        if (p.onGround() && f == null) return;
        boolean ointment = p.hasEffect(ModEffects.WITCH_OINTMENT);
        Vec3 v0 = p.getDeltaMovement(), v = v0;
        double floor = p.isShiftKeyDown() ? DESCEND : ointment ? 0 : SINK;
        if (v.y < floor) v = new Vec3(v.x, floor, v.z);
        p.resetFallDistance();
        long now = p.level().getGameTime();
        if (f != null && f.mode() == Mode.SAIL) {
            if (now > f.until()) land(p);
            else v = v.lerp(p.getLookAngle().scale(SAIL_SPEED * (ointment ? 1.5 : 1)), 0.2);
        } else if (f != null) {
            Vec3 to = f.anchor().subtract(p.position());
            if (to.length() < ARRIVED) { land(p); say(p, "message.fatemagecraft.touko_travel_arrived"); }
            else if (now % 20 == 0 && !PranaService.channel(p, ModAttachments.get(p), FUEL, null).success()) {
                land(p);
                say(p, "message.fatemagecraft.touko_travel_spent");
            } else {
                v = v.scale(0.85).add(to.scale(PULL));
                if (v.length() > MAX_PULL) v = v.normalize().scale(MAX_PULL);
            }
        }
        if (now % 10 == 0 && GoblinNest.storm(p))   // the rain's turbulence, unless the goblins steady the broom
            v = v.add((p.getRandom().nextDouble() - 0.5) * BUFFET, (p.getRandom().nextDouble() - 0.6) * BUFFET, (p.getRandom().nextDouble() - 0.5) * BUFFET);
        if (now % 3 == 0 && p.level() instanceof ServerLevel level)
            MagicFx.motes(level, p.position(), 2, 0.2, 0.01, f != null && f.mode() == Mode.ANCHOR ? ANCHOR_COLOR : SAIL_COLOR);
        if (!v.equals(v0)) move(p, v);
    }

    // ---- the propulsions ---------------------------------------------------------------------

    /** The Jet Method: the greatest air speed, for a moment. */
    public static final class JetMethod extends SignatureCraft {
        public JetMethod() { super(null, null, 12f, 12f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!mounted(caster)) return;
            land(caster);
            move(caster, caster.getLookAngle().scale(JET_SPEED * Math.max(1f, mystery)));
            MagicFx.motes(level, caster.position(), 30, 0.4, 0.2, SAIL_COLOR);
            level.playSound(null, caster.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1f, 0.8f);
        }
    }

    /** The Ether Sail: cheap, a steady glide where the magus looks. */
    public static final class EtherSail extends SignatureCraft {
        public EtherSail() { super(null, null, 3f, 3f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!mounted(caster)) return;
            FLIGHTS.put(caster.getUUID(), new Flight(Mode.SAIL, Vec3.ZERO, level.getGameTime() + (long) (SAIL_TICKS * mystery)));
            MagicFx.motes(level, caster.position().add(0, 1, 0), 20, 0.6, 0.02, SAIL_COLOR);
            level.playSound(null, caster.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 0.4f, 1.4f);
        }
    }

    /** Touko Travel: an anchor at the destination, and its elastic pull. */
    public static final class ToukoTravel extends SignatureCraft {
        public ToukoTravel() { super(null, null, 6f, 6f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!mounted(caster)) return;
            if (!caster.hasInfiniteMaterials() && !caster.getUUID().equals(TOUKO)) {
                if (Patents.count(caster) < ROYALTY) { say(caster, "message.fatemagecraft.touko_travel_royalty", ROYALTY); return; }
                Patents.pay(caster, ROYALTY);
            }
            Vec3 anchor = aimEnd(caster, RANGE);
            FLIGHTS.put(caster.getUUID(), new Flight(Mode.ANCHOR, anchor, Long.MAX_VALUE));
            MagicFx.circle(caster, 30, ANCHOR_COLOR, 8);   // the launching circle
            MagicFx.motes(level, anchor, 30, 0.5, 0.05, ANCHOR_COLOR);
            level.playSound(null, caster.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1f, 1.2f);
            say(caster, "message.fatemagecraft.touko_travel_anchor", (int) anchor.distanceTo(caster.position()));
        }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onPlayerTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p) { tick(p); GoblinNest.tick(p); }
        }
    }
}
