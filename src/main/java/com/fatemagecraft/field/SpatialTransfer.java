package com.fatemagecraft.field;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spatial Transportation (空間転移) within one's own territory, and a Workshop's spatial alteration.
 * <p>
 * TYPE-MOON wiki, "Spatial Transportation": it is "magecraft in the realm of Magic", "nearly impossible to accomplish
 * … in the present", needing "Command Spells, knowledge from the Age of Gods, or other special circumstances". The
 * special circumstance a magus can make is territory: "Medea requires the use of her Temple to utilize it", and "Souren
 * Araya can use it within" his field "due to it being like a part of his body". So a magus transfers only inside a
 * Workshop of their own ({@link #territory}), and only from one spot of it to another.
 * <p>
 * Spatial alteration. Fate/Zero, Kayneth's hotel floor: "twenty-four layers of bounded barriers … and mystical spatial
 * alteration". Canon never says what the alteration does; here an old enough Workshop turns intruders around: one
 * walking inward through it is now and then set back a short way along their path, facing out ({@link #step}).
 * Who counts as an intruder is {@link WorkshopService#intruding}'s answer, so the owner and invited guests never are.
 * <p>
 * Canon also says "enforced transference … can be warded by Artoria's high Magic Resistance". The mod has Magic
 * Resistance only on Servants ({@code ServantEntity}), and only players intrude in a Workshop, so nothing here reads it.
 * <p>
 * [gap-fill] {@link #TRANSFER_TIER}, {@link #ALTER_TIER}, {@link #ALTER_TICKS}, {@link #TURN_BACK}, the cooldown
 * {@link #COOLDOWN_TICKS}, and that Workshop tier is what lets its space be bent.
 */
public final class SpatialTransfer {
    private SpatialTransfer() {}

    /** [gap-fill] An established Workshop (3 days) and older is enough of one's body to transfer within. */
    public static final int TRANSFER_TIER = 1;
    /** [gap-fill] An old Workshop (10 days) and older alters its space against intruders. */
    public static final int ALTER_TIER = 2;
    /** [gap-fill] An intruder is turned after each 5 s spent walking inward. */
    public static final int ALTER_TICKS = 100;
    /** [gap-fill] How far back along their path a turned intruder is set. */
    public static final double TURN_BACK = 6;
    /** [gap-fill] 3 s between transfers. */
    public static final int COOLDOWN_TICKS = 60;
    public static final int COLOR = 0x9A7FE8, FAINT = 0x6E6390;

    public enum Refusal { NOT_TERRITORY, TOO_YOUNG, OUTSIDE, COOLDOWN, NO_ROOM }

    private static final Map<UUID, Long> NEXT = new ConcurrentHashMap<>();

    /**
     * Whether {@code p} may transfer to {@code to}: null if so, else why not. The one check of "this is the caster's own
     * territory, and the spot lies in it". A Hounouden ({@link Hounouden}) widens it: no tier gate, and no cooldown.
     */
    public static @Nullable Refusal territory(ServerPlayer p, BlockPos to) {
        WorkshopBlockEntity w = WorkshopService.inside(p);
        if (w == null || !w.isActive()) return Refusal.NOT_TERRITORY;
        if (w.tier() < TRANSFER_TIER && !w.hounouden()) return Refusal.TOO_YOUNG;   // Hounouden: "anywhere within his Bounded Field"
        return w.contains(to) ? null : Refusal.OUTSIDE;
    }

    /** Transfers {@code p} to stand at {@code to} if their territory allows it; null on success, else why not. */
    public static @Nullable Refusal transfer(ServerPlayer p, Vec3 to) {
        Refusal r = territory(p, BlockPos.containing(to));
        if (r != null) return r;
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        boolean hounouden = Hounouden.of(p) != null;   // "instant teleportation": no cooldown
        if (!hounouden && now < NEXT.getOrDefault(p.getUUID(), Long.MIN_VALUE)) return Refusal.COOLDOWN;
        if (!level.noCollision(p, p.getBoundingBox().move(to.subtract(p.position())))) return Refusal.NO_ROOM;
        if (!hounouden) NEXT.put(p.getUUID(), now + COOLDOWN_TICKS);
        move(p, to, p.getYRot(), COLOR, 14);
        level.playSound(null, BlockPos.containing(to), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.5f, 1.6f);
        return null;
    }

    /** Moves {@code p} within its level, with a distortion of {@code n} motes at both ends. */
    private static void move(ServerPlayer p, Vec3 to, float yaw, int rgb, int n) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 h = new Vec3(0, p.getBbHeight() * 0.5, 0);
        MagicFx.motes(level, p.position().add(h), n, 0.5, 0.03, rgb);
        p.teleportTo(level, to.x, to.y, to.z, Set.of(), yaw, p.getXRot(), false);
        MagicFx.motes(level, to.add(h), n, 0.5, 0.03, rgb);
        if (n > 8) MagicFx.shards(level, to.add(h), n / 2, 0.12, rgb);
    }

    // ---- spatial alteration ----

    private static final Map<UUID, Vec3> LAST = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> WALKED = new ConcurrentHashMap<>();

    /**
     * One tick of {@code p}'s walk from {@code from}: an intruder in an old enough Workshop who has walked inward for
     * {@link #ALTER_TICKS} ticks is set {@link #TURN_BACK} blocks back along their path, facing out. True if turned.
     */
    public static boolean step(ServerPlayer p, Vec3 from) {
        WorkshopBlockEntity w = WorkshopService.intruding(p);
        Vec3 core = w == null ? null : Vec3.atCenterOf(w.getBlockPos());
        Vec3 d = p.position().subtract(from).multiply(1, 0, 1);
        if (w == null || w.tier() < ALTER_TIER || d.lengthSqr() < 1e-6
                || horizontal(p.position(), core) >= horizontal(from, core)) return false;
        if (WALKED.merge(p.getUUID(), 1, Integer::sum) < ALTER_TICKS) return false;
        WALKED.remove(p.getUUID());
        d = d.normalize();
        ServerLevel level = (ServerLevel) p.level();
        for (double back = TURN_BACK; back >= 1; back--) {
            Vec3 to = p.position().subtract(d.scale(back));
            if (!level.noCollision(p, p.getBoundingBox().move(to.subtract(p.position())))) continue;
            move(p, to, (float) Math.toDegrees(Math.atan2(d.x, -d.z)), FAINT, 5);   // facing back the way they came
            return true;
        }
        return false;
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return a.subtract(b).multiply(1, 0, 1).lengthSqr();
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onPlayerTick(PlayerTickEvent.Post event) {
            if (!(event.getEntity() instanceof ServerPlayer p)) return;
            if (WorkshopService.intruding(p) == null) {
                LAST.remove(p.getUUID());
                WALKED.remove(p.getUUID());
                return;
            }
            Vec3 from = LAST.put(p.getUUID(), p.position());
            if (from != null && from.distanceToSqr(p.position()) < 64) step(p, from);   // not across a teleport
        }
    }
}
