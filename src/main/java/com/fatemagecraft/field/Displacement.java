package com.fatemagecraft.field;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Displacement (置換), "a practice of substituting something with something else" (TYPE-MOON wiki, "Displacement
 * Magecraft"), researched "by an old lineage that doesn't affiliate with the Clock Tower": the Ainsworth. Their feats
 * stand here: they "change the relations of doors and windows in a building", so one door opens onto another in an
 * instant; they place "hostile projectiles behind the enemy"; and a field specialised in Displacement means "trying to
 * enter it will warp a person so they immediately exit on the other side of the field" ({@link BoundedFieldMode#DISPLACE}).
 * The common half of the art, Shape Replacement, is the craft {@code shape_replacement}.
 * <p>
 * [gap-fill] {@link #DOOR_RANGE}, {@link #DOOR_TICKS}, {@link #GUARD_TICKS}, the guard's look-ahead, DISPLACE on circles
 * raised by one who knows the Ainsworth crafts, the owner and the Workshop's invited guests passing it, and
 * {@link #GRIMOIRE_CHANCE}.
 */
public final class Displacement {
    private Displacement() {}

    /** [gap-fill] How far apart two linked doors may stand, in blocks. */
    public static final double DOOR_RANGE = 48;
    /** [gap-fill] How long a door link holds: 5 minutes. */
    public static final int DOOR_TICKS = 6000;
    /** [gap-fill] How long a marked door waits for its partner: 1 minute. */
    public static final int MARK_TICKS = 1200;
    /** [gap-fill] How long the guard against projectiles lasts: 10 s. */
    public static final int GUARD_TICKS = 200;
    /** [gap-fill] Chance a slain heretic magus carries the Ainsworth grimoire (rarer than an Atlas text). */
    public static final float GRIMOIRE_CHANCE = 0.03f;
    /** The warped shimmer at both ends of a displacement. */
    public static final int COLOR = 0x7FE0C8, WARP = 0xB58CFF;
    /** The author written into the Ainsworth grimoire. */
    public static final String AINSWORTH = "Ainsworth";

    /** The Ainsworth crafts, all taught by their one grimoire; DISPLACE answers to those who know them. */
    public static List<Identifier> ainsworthCrafts() {
        return List.of(ModMagecraft.DOOR_DISPLACEMENT.getId(), ModMagecraft.PROJECTILE_DISPLACEMENT.getId());
    }

    /** The rare Ainsworth grimoire: the old lineage outside the Clock Tower keeps it to itself. */
    public static ItemStack grimoire() {
        return com.fatemagecraft.lineage.GrimoireItem.written(ModMagecraft.DOOR_DISPLACEMENT.getId(), AINSWORTH, true);
    }

    public static boolean isAinsworth(Identifier craft) { return ainsworthCrafts().contains(craft); }

    /** DISPLACE takes a circle raised by one who knows the Ainsworth crafts, as ISOLATE does ({@link Isolation#canRaise}). */
    public static boolean canRaise(BoundedFieldBlockEntity be, ServerPlayer owner) {
        return be.anchor().ritual && ModAttachments.get(owner).knows(ModMagecraft.DOOR_DISPLACEMENT.getId());
    }

    /** The warped shimmer: space folding in at one end and out at the other. */
    public static void shimmer(ServerLevel level, Vec3 at) {
        MagicFx.shards(level, at, 10, 0.15, WARP);
        MagicFx.motes(level, at, 12, 0.4, 0.02, COLOR);
    }

    /** Moves {@code e} to {@code to} with the warped shimmer at both ends. */
    private static void warp(Entity e, Vec3 to) {
        if (!(e.level() instanceof ServerLevel level)) return;
        Vec3 h = new Vec3(0, e.getBbHeight() * 0.5, 0);
        shimmer(level, e.position().add(h));
        e.teleportTo(to.x, to.y, to.z);
        shimmer(level, to.add(h));
        level.playSound(null, BlockPos.containing(to), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6f, 1.4f);
    }

    // ---- doors ----

    private record Link(ResourceKey<Level> dim, BlockPos a, BlockPos b, long until) {}
    private record Mark(ResourceKey<Level> dim, BlockPos pos, long until) {}

    // shortcut: links and marks live in memory; a restart breaks them
    private static final List<Link> LINKS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, Mark> MARKS = new ConcurrentHashMap<>();
    /** The linked door each entity last stood in, so arriving in one does not send it straight back. */
    private static final Map<UUID, BlockPos> IN_DOOR = new ConcurrentHashMap<>();

    /** The lower half of the door at {@code pos}, or null if there is no door. */
    public static @Nullable BlockPos door(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof DoorBlock)) return null;
        return s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    public enum DoorResult { MARKED, LINKED, TOO_FAR }

    /** The caster marks the door at {@code pos}: the first is held, the second is linked to it. */
    public static DoorResult markDoor(ServerLevel level, ServerPlayer caster, BlockPos pos) {
        long now = level.getGameTime();
        Mark m = MARKS.get(caster.getUUID());
        shimmer(level, Vec3.atCenterOf(pos));
        if (m == null || m.dim != level.dimension() || now >= m.until || m.pos.equals(pos)) {
            MARKS.put(caster.getUUID(), new Mark(level.dimension(), pos, now + MARK_TICKS));
            return DoorResult.MARKED;
        }
        if (!m.pos.closerThan(pos, DOOR_RANGE)) return DoorResult.TOO_FAR;
        MARKS.remove(caster.getUUID());
        LINKS.removeIf(l -> l.dim == level.dimension() && (l.a.equals(pos) || l.b.equals(pos) || l.a.equals(m.pos) || l.b.equals(m.pos)));
        LINKS.add(new Link(level.dimension(), m.pos, pos, now + DOOR_TICKS));
        shimmer(level, Vec3.atCenterOf(m.pos));
        return DoorResult.LINKED;
    }

    /** The door linked to the one at {@code pos}, or null. */
    public static @Nullable BlockPos linked(Level level, BlockPos pos) {
        long now = level.getGameTime();
        for (Link l : LINKS) {
            if (now >= l.until) { LINKS.remove(l); continue; }
            if (l.dim != level.dimension()) continue;
            if (l.a.equals(pos)) return l.b;
            if (l.b.equals(pos)) return l.a;
        }
        return null;
    }

    /** Sends {@code e} through a linked door it has just stepped into. True if it went. Public for tests. */
    public static boolean throughDoor(LivingEntity e) {
        BlockPos at = e.blockPosition();
        BlockPos other = LINKS.isEmpty() ? null : linked(e.level(), at);
        if (other == null) { IN_DOOR.remove(e.getUUID()); return false; }
        if (at.equals(IN_DOOR.get(e.getUUID()))) return false;
        if (door(e.level(), other) == null) { LINKS.removeIf(l -> l.a.equals(other) || l.b.equals(other)); return false; }
        warp(e, Vec3.atBottomCenterOf(other));
        IN_DOOR.put(e.getUUID(), other);
        return true;
    }

    // ---- projectiles ----

    // shortcut: guards live in memory; a restart drops them
    private static final Map<UUID, Long> GUARDS = new ConcurrentHashMap<>();

    public static void guard(LivingEntity caster) {
        GUARDS.put(caster.getUUID(), caster.level().getGameTime() + GUARD_TICKS);
        if (caster.level() instanceof ServerLevel level) shimmer(level, caster.position().add(0, 1, 0));
    }

    public static boolean guarded(LivingEntity e) {
        Long until = GUARDS.get(e.getUUID());
        return until != null && e.level().getGameTime() < until;
    }

    /**
     * A hostile projectile about to strike a guarded caster is placed behind its shooter, still flying, now at them.
     * It becomes the caster's, so it cannot turn on the caster again. True if it was moved. Public for tests.
     */
    public static boolean turn(Projectile pr) {
        if (!(pr.level() instanceof ServerLevel level) || !(pr.getOwner() instanceof LivingEntity shooter)) return false;
        Vec3 a = pr.position(), b = a.add(pr.getDeltaMovement().scale(2));   // [gap-fill] two ticks' look-ahead
        for (var e : GUARDS.entrySet()) {
            if (level.getGameTime() >= e.getValue()) { GUARDS.remove(e.getKey(), e.getValue()); continue; }
            if (!(level.getEntity(e.getKey()) instanceof LivingEntity caster) || caster == shooter) continue;
            var box = caster.getBoundingBox().inflate(0.5);
            if (!box.contains(a) && box.clip(a, b).isEmpty()) continue;
            Vec3 away = shooter.position().subtract(caster.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, shooter.getYRot()).reverse() : away.normalize();
            double speed = Math.max(0.5, pr.getDeltaMovement().length());
            Vec3 behind = shooter.getBoundingBox().getCenter().add(away.scale(2.5));
            shimmer(level, a);
            pr.setPos(behind);
            pr.setDeltaMovement(away.scale(-speed));
            pr.setOwner(caster);
            pr.needsSync = true;
            shimmer(level, behind);
            return true;
        }
        return false;
    }

    // ---- the DISPLACE field ----

    /** Where each player stood last tick: a player's own move comes in by packet, not in its tick. */
    private static final Map<UUID, Vec3> LAST = new ConcurrentHashMap<>();

    /** Whether {@code e} passes the field: its owner and the guests invited into the owner's Workshop. */
    private static boolean passes(BoundedFieldBlockEntity f, LivingEntity e) {
        if (!f.isIntruder(e)) return true;
        WorkshopBlockEntity ws = f.workshop();
        return ws != null && ws.invited(e.getUUID());
    }

    /**
     * An intruder whose move from {@code from} entered a DISPLACE field is set out straight across it, past the far
     * edge along the line it came in on. True if it was moved. Public for tests.
     */
    public static boolean displace(LivingEntity e, Vec3 from) {
        Vec3 p = e.position();
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(e.level())) {
            if (f.isRemoved() || f.mode() != BoundedFieldMode.DISPLACE || !f.isPowered()) continue;
            if (f.contains(from) || !f.contains(p) || passes(f, e)) continue;
            Vec3 c = f.center();
            Vec3 d = p.subtract(from).multiply(1, 0, 1);
            if (d.lengthSqr() < 1e-6) d = c.subtract(p).multiply(1, 0, 1);
            if (d.lengthSqr() < 1e-6) continue;
            d = d.normalize();
            // the far crossing of the line p + t·d with the circle of radius r + 1 about c (horizontally)
            Vec3 rel = p.subtract(c).multiply(1, 0, 1);
            double r = f.radius() + 1, bb = d.dot(rel), t = -bb + Math.sqrt(bb * bb - (rel.lengthSqr() - r * r));
            warp(e, p.add(d.scale(t)));
            return true;
        }
        return false;
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onEntityTickPre(EntityTickEvent.Pre event) {
            if (!GUARDS.isEmpty() && event.getEntity() instanceof Projectile pr && !pr.level().isClientSide()) turn(pr);
        }

        @SubscribeEvent
        public static void onEntityTick(EntityTickEvent.Post event) {
            if (!(event.getEntity() instanceof LivingEntity e) || !(e.level() instanceof ServerLevel)) return;
            Vec3 from = new Vec3(e.xo, e.yo, e.zo);
            if (e instanceof ServerPlayer p) {
                from = LAST.get(p.getUUID());
                if (from != null && from.distanceToSqr(p.position()) < 64) displace(p, from);   // not across a teleport
                LAST.put(p.getUUID(), p.position());
            } else displace(e, from);
            if (!LINKS.isEmpty() || !IN_DOOR.isEmpty()) throughDoor(e);
        }
    }
}
