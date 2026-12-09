package com.fatemagecraft.vfx;

import com.fatemagecraft.network.VfxPayload;
import com.fatemagecraft.registry.ModParticles;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-side visual effects. Every effect in the mod goes through here: the mod's own particles
 * (sprites painted in Blockbench) and rendered effects drawn by the client's VfxRenderer.
 * Nothing here touches gameplay.
 */
public final class MagicFx {
    private MagicFx() {}

    /** Rendered effects reach clients within this range. */
    private static final double RANGE = 96;

    // =====================================================================================
    // Particles
    // =====================================================================================

    private static ColorParticleOption tint(ParticleType<ColorParticleOption> type, int rgb) {
        return ColorParticleOption.create(type, 0xFF000000 | (rgb & 0xFFFFFF));
    }

    /** Glowing motes of prana, drifting out with {@code speed}. */
    public static void motes(ServerLevel level, Vec3 at, int count, double spread, double speed, int rgb) {
        level.sendParticles(tint(ModParticles.PRANA_MOTE.get(), rgb), at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    /** Circuit filaments in a body-shaped volume. */
    public static void sparks(ServerLevel level, Vec3 at, int count, double sx, double sy, double sz, int rgb) {
        level.sendParticles(tint(ModParticles.CIRCUIT_SPARK.get(), rgb), at.x, at.y, at.z, count, sx, sy, sz, 0.02);
    }

    /** As {@link #sparks}, but only to one viewer. */
    public static void sparksFor(ServerPlayer viewer, Vec3 at, int count, double sx, double sy, double sz, int rgb) {
        viewer.level().sendParticles(viewer, tint(ModParticles.CIRCUIT_SPARK.get(), rgb), false, false,
                at.x, at.y, at.z, count, sx, sy, sz, 0.02);
    }

    /** Shards of a broken gem, flung out with {@code speed}. */
    public static void shards(ServerLevel level, Vec3 at, int count, double speed, int rgb) {
        level.sendParticles(tint(ModParticles.GEM_SHARD.get(), rgb), at.x, at.y, at.z, count, 0.1, 0.1, 0.1, speed);
    }

    /** Rune glyphs rising from a working. */
    public static void glyphs(ServerLevel level, Vec3 at, int count, double spread, int rgb) {
        level.sendParticles(tint(ModParticles.ARIA_GLYPH.get(), rgb), at.x, at.y, at.z, count, spread, spread * 0.5, spread, 0.02);
    }

    public static void mercury(ServerLevel level, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(ModParticles.MERCURY_DROP.get(), at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    public static void curse(ServerLevel level, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(ModParticles.CURSE_SMOKE.get(), at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    /**
     * Crows circling {@code target} and stooping on it (the Excarnation Rite). Each is sent alone
     * with a count of zero, so the client gets the offset to the circle's centre exactly.
     */
    public static void crows(ServerLevel level, net.minecraft.world.entity.LivingEntity target, int count) {
        var r = level.getRandom();
        Vec3 centre = target.position().add(0, target.getBbHeight() * 0.75, 0);
        for (int i = 0; i < count; i++) {
            double a = r.nextDouble() * Math.PI * 2, rad = 1.3 + r.nextDouble() * 0.7;
            Vec3 at = target.position().add(Math.cos(a) * rad, target.getBbHeight() + 0.3 + r.nextDouble() * 0.9, Math.sin(a) * rad);
            level.sendParticles(ModParticles.CROW.get(), at.x, at.y, at.z, 0, centre.x - at.x, centre.y - at.y, centre.z - at.z, 1.0);
        }
    }

    /** Any of the mod's untinted particles (hearts, cloud, ink, stone chips, flame, water) at {@code at}. */
    public static void puff(ServerLevel level, net.minecraft.core.particles.SimpleParticleType type, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(type, at.x, at.y, at.z, count, spread, spread * 0.5, spread, speed);
    }

    /** A line of particles from {@code from} to {@code to}, about {@code perBlock} per block. */
    public static void stream(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double perBlock) {
        Vec3 d = to.subtract(from);
        int steps = (int) Math.max(2, d.length() * perBlock);
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.add(d.scale(i / (double) steps));
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    public static ColorParticleOption mote(int rgb) {
        return tint(ModParticles.PRANA_MOTE.get(), rgb);
    }

    // =====================================================================================
    // Rendered effects
    // =====================================================================================

    /** A magic circle under {@code caster} for {@code ticks}, in {@code rgb}, with {@code segments} rings of glyphs. */
    public static void circle(ServerPlayer caster, int ticks, int rgb, int segments) {
        send(caster.level(), caster.position(), new VfxPayload(VfxPayload.Kind.CIRCLE, caster.getId(), caster.position(),
                Vec3.ZERO, 0xFF000000 | rgb, Math.max(1, segments), ticks));
    }

    public static void circleStop(ServerPlayer caster) {
        send(caster.level(), caster.position(), new VfxPayload(VfxPayload.Kind.CIRCLE_STOP, caster.getId(), caster.position(),
                Vec3.ZERO, 0, 0, 0));
    }

    /** The Jeweled Sword's beam from {@code caster}'s hand to {@code end}. */
    public static void beam(ServerPlayer caster, Vec3 end, int ticks) {
        beam(caster, end, ticks, 0xFFFFFF, 1f);
    }

    /** A tinted beam; {@code width} scales the Jeweled Sword's ribbon (1 = full width). */
    public static void beam(net.minecraft.world.entity.LivingEntity caster, Vec3 end, int ticks, int rgb, float width) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        send(level, caster.position(), new VfxPayload(VfxPayload.Kind.BEAM, caster.getId(), caster.position(),
                end, 0xFF000000 | rgb, width, ticks));
    }

    /** A holy sword's torrent of light from {@code caster} to {@code end}, {@code width} times the Jeweled Sword's. */
    public static void holyBeam(net.minecraft.world.entity.LivingEntity caster, Vec3 end, int ticks, int rgb, float width) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        send(level, caster.position(), new VfxPayload(VfxPayload.Kind.HOLY_BEAM, caster.getId(), caster.position(),
                end, 0xFF000000 | rgb, width, ticks));
    }

    /** Sakura's Shadow Tendril: a dark spear that writhes out from {@code caster} to {@code end}, then withdraws. */
    public static void tendril(ServerPlayer caster, Vec3 end, int ticks) {
        send(caster.level(), caster.position(), new VfxPayload(VfxPayload.Kind.TENDRIL, caster.getId(), caster.position(),
                end, 0xFF000000 | com.fatemagecraft.matou.MatouCrafts.SHADOW, 1f, ticks));
    }

    /** An expanding ring and flash at {@code at} reaching {@code radius} blocks. */
    public static void shockwave(ServerLevel level, Vec3 at, float radius, int rgb) {
        send(level, at, new VfxPayload(VfxPayload.Kind.SHOCKWAVE, -1, at, Vec3.ZERO, 0xFF000000 | rgb, radius, 14));
    }

    /** A Mystic Eye effect on {@code target}, for everyone near it. */
    public static void eye(VfxPayload.Kind kind, net.minecraft.world.entity.LivingEntity target, int rgb, float size, int ticks) {
        if (target.level() instanceof ServerLevel level)
            send(level, target.position(), new VfxPayload(kind, target.getId(), target.position(), Vec3.ZERO, 0xFF000000 | rgb, size, ticks));
    }

    /** A Mystic Eye effect only {@code viewer} sees (eyes whose sight is the seer's own). */
    public static void eyeFor(ServerPlayer viewer, VfxPayload.Kind kind, int entity, Vec3 at, int rgb, float size, int ticks) {
        if (viewer.connection != null && viewer.connection.hasChannel(VfxPayload.TYPE))
            PacketDistributor.sendToPlayer(viewer, new VfxPayload(kind, entity, at, Vec3.ZERO, 0xFF000000 | rgb, size, ticks));
    }

    /** Sends to nearby players whose client speaks our channel (skips fake and mock players). */
    private static void send(ServerLevel level, Vec3 at, VfxPayload payload) {
        for (ServerPlayer p : level.players()) {
            if (p.connection == null || !p.connection.hasChannel(VfxPayload.TYPE)) continue;
            if (p.distanceToSqr(at) > RANGE * RANGE) continue;
            PacketDistributor.sendToPlayer(p, payload);
        }
    }

}
