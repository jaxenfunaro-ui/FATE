package com.fatemagecraft.field;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Barriers isolated from space, after Souren Araya in Kara no Kyoukai ch. 5 (TYPE-MOON wiki, "Souren Araya"): he
 * "subdued Shiki by imprisoning her within a barrier isolated from space", and spoke of "his barrier alienating it
 * from the outside world". A Bounded Field at its purest: one cuts "off and isolating that space from the
 * outside world" (wiki, "Bounded Field"). Two kinds stand here: a field in {@link BoundedFieldMode#ISOLATE} mode, and the
 * small cage the craft {@code spatial_isolation} shuts around one target. While one stands nothing crosses it either
 * way: no living thing walks through, no projectile flies through, no blow lands across it. Its owner passes.
 * <p>
 * It is space that is shut, not the body, which is Touko's laugh at his "mistake to imprison Shiki within a barrier
 * isolated from space rather than locking her physically": the Mystic Eyes of Death Perception see its lines, and a
 * blow struck across it with them open cuts it down at once. A magus whose barrier is cut feels it, as the building
 * "is linked to his body" and Shiki "cut down his barrier, which caused him to suffer pain".
 * <p>
 * [gap-fill] The owner passing their own barrier, the cage's {@link #CAGE_RADIUS} and {@link #CAGE_TICKS}, the
 * {@link #PAIN} the owner takes, and ISOLATE only on circles raised by one who knows the craft.
 */
public final class Isolation {
    private Isolation() {}

    /** [gap-fill] The cage's radius around its target, in blocks. */
    public static final double CAGE_RADIUS = 2.5;
    /** [gap-fill] How long a cast cage stands: 30 s. */
    public static final int CAGE_TICKS = 600;
    /** [gap-fill] What the owner of a cut barrier takes: two hearts. */
    public static final float PAIN = 4f;
    /** The pale wall's colour (same as {@link BoundedFieldMode#ISOLATE}). */
    public static final int COLOR = 0xDDE6F0;
    /** The flash of a cut: the dark of the lines of death. */
    private static final int CUT_COLOR = 0x0A0A18;

    /** A standing barrier: a sphere, its owner, and what ending it does. */
    public record Barrier(Vec3 center, double radius, @Nullable UUID owner, Runnable end) {
        public boolean inside(Vec3 p) { return p.distanceToSqr(center) <= radius * radius; }
    }

    private record Cage(ResourceKey<Level> dim, Vec3 center, UUID caster, long until) {}

    // shortcut: cages live in memory, one per target; a restart frees them
    private static final Map<UUID, Cage> CAGES = new ConcurrentHashMap<>();
    /** Where each player stood last tick: a player's own move comes in by packet, not in its tick. */
    private static final Map<UUID, Vec3> LAST = new ConcurrentHashMap<>();

    /** ISOLATE takes a circle raised by one who knows the craft, as Norikata's time modes do ({@code TimeField.canRaise}). */
    public static boolean canRaise(BoundedFieldBlockEntity be, ServerPlayer owner) {
        return be.anchor().ritual && ModAttachments.get(owner).knows(com.fatemagecraft.registry.ModMagecraft.SPATIAL_ISOLATION.getId());
    }

    /** Shuts {@code target} in a cage centred where it stands, for {@link #CAGE_TICKS}. */
    public static void cage(ServerLevel level, LivingEntity target, LivingEntity caster) {
        Vec3 c = target.position();
        CAGES.put(target.getUUID(), new Cage(level.dimension(), c, caster.getUUID(), level.getGameTime() + CAGE_TICKS));
        wall(level, c, CAGE_RADIUS);
        MagicFx.shockwave(level, c.add(0, 0.1, 0), (float) CAGE_RADIUS, COLOR);
        level.playSound(null, target, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.6f);
    }

    /** Whether {@code target} stands in a cast cage. */
    public static boolean caged(LivingEntity target) {
        Cage c = CAGES.get(target.getUUID());
        return c != null && c.dim == target.level().dimension() && target.level().getGameTime() < c.until;
    }

    /** Every barrier standing in {@code level}. */
    public static List<Barrier> barriers(Level level) {
        List<Barrier> out = new ArrayList<>();
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(level)) {
            if (f.isRemoved() || f.mode() != BoundedFieldMode.ISOLATE || !f.isPowered()) continue;
            BlockPos pos = f.getBlockPos();
            out.add(new Barrier(f.center(), f.radius(), f.owner(), () -> level.setBlock(pos,
                    f.getBlockState().setValue(BoundedFieldBlock.MODE, BoundedFieldMode.OFF), 3)));
        }
        if (CAGES.isEmpty()) return out;
        long now = level.getGameTime();
        for (var e : CAGES.entrySet()) {
            Cage c = e.getValue();
            if (c.dim != level.dimension()) continue;
            if (now >= c.until) { CAGES.remove(e.getKey(), c); continue; }
            out.add(new Barrier(c.center, CAGE_RADIUS, c.caster, () -> CAGES.remove(e.getKey(), c)));
        }
        return out;
    }

    /** The barrier between {@code a} and {@code b} that {@code who} may not cross, if any. */
    public static @Nullable Barrier between(Level level, Vec3 a, Vec3 b, @Nullable Entity who) {
        for (Barrier x : barriers(level)) {
            if (x.inside(a) == x.inside(b)) continue;
            if (who != null && who.getUUID().equals(x.owner)) continue;
            return x;
        }
        return null;
    }

    /**
     * Turns {@code e} back if its move from {@code from} crossed a barrier: it goes back to where it stood and is
     * thrown away from the wall, with REPEL's push ({@link SignatureCraft#shove}), inverted for those inside.
     * True if it was turned back. Public for tests.
     */
    public static boolean hold(LivingEntity e, Vec3 from) {
        Barrier x = between(e.level(), from, e.position(), e);
        if (x == null) return false;
        boolean in = x.inside(from);
        if (e instanceof ServerPlayer sp) sp.teleportTo(from.x, from.y, from.z);
        else e.setPos(from);
        e.setDeltaMovement(Vec3.ZERO);
        SignatureCraft.shove(e, x.center, in ? -0.4 : 0.4, 0.05);
        if (e.level() instanceof ServerLevel sl)
            MagicFx.sparks(sl, from.add(0, e.getBbHeight() * 0.5, 0), 6, 0.2, 0.4, 0.2, COLOR);
        return true;
    }

    /**
     * Death Perception's line-cutting (from {@code EyeEvents}): a blow struck across a barrier by {@code cutter}
     * cuts it down. Its owner, if a magus, takes {@link #PAIN}. True if one was cut.
     */
    public static boolean cut(ServerLevel level, Player cutter, Vec3 from, Vec3 to) {
        Barrier x = between(level, from, to, cutter);
        if (x == null) return false;
        x.end.run();
        Vec3 at = from.lerp(to, 0.5).add(0, 1, 0);
        MagicFx.shards(level, at, 24, 0.3, COLOR);
        MagicFx.sparks(level, at, 16, 0.4, 0.6, 0.4, CUT_COLOR);
        MagicFx.shockwave(level, x.center.add(0, 0.1, 0), (float) x.radius, COLOR);
        level.playSound(null, BlockPos.containing(at), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
        pain(level, x.owner);
        return true;
    }

    /** The owner of a cut barrier, if a magus, takes {@link #PAIN}: the field is linked to their body (also {@link Hounouden}, and Souren Araya). */
    public static void pain(ServerLevel level, @Nullable UUID owner) {
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (p != null && ModAttachments.get(p).isAwakened())
            p.hurtServer(p.level(), p.damageSources().magic(), PAIN);
        else if (owner != null) SourenAraya.pain(level, owner);
    }

    /** The pale wall: rings of motes up the boundary. */
    public static void wall(ServerLevel level, Vec3 c, double r) {
        int n = (int) (8 + r * 2);
        for (int ring = 0; ring < 3; ring++) {
            double y = ring * 0.9;
            double rr = Math.sqrt(Math.max(0, r * r - y * y));
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * (i + ring * 0.5) / n;
                MagicFx.motes(level, c.add(Math.cos(a) * rr, y + 0.1, Math.sin(a) * rr), 1, 0.05, 0.005, COLOR);
            }
        }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onEntityTick(EntityTickEvent.Post event) {
            Entity e = event.getEntity();
            if (!(e.level() instanceof ServerLevel level)) return;
            if (e instanceof ServerPlayer p) {
                Vec3 from = LAST.get(p.getUUID());
                if (from != null && from.distanceToSqr(p.position()) < 64) hold(p, from);   // not across a teleport
                LAST.put(p.getUUID(), p.position());
            } else if (e instanceof LivingEntity l) {
                hold(l, new Vec3(l.xo, l.yo, l.zo));
            } else if (e instanceof Projectile pr && between(level, new Vec3(pr.xo, pr.yo, pr.zo), pr.position(), pr.getOwner()) != null) {
                MagicFx.sparks(level, pr.position(), 8, 0.2, 0.2, 0.2, COLOR);
                pr.discard();
            }
        }

        /** Nothing is hurt across a barrier. Runs after EyeEvents, so a Death Perception cut has already opened it. */
        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onIncomingDamage(LivingIncomingDamageEvent event) {
            Vec3 from = event.getSource().getSourcePosition();
            if (from != null && between(event.getEntity().level(), from, event.getEntity().position(), event.getSource().getEntity()) != null)
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onLevelTick(LevelTickEvent.Post event) {
            if (CAGES.isEmpty() || !(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 5 != 0) return;
            for (Cage c : CAGES.values()) if (c.dim == level.dimension() && level.getGameTime() < c.until) wall(level, c.center, CAGE_RADIUS);
        }
    }
}
