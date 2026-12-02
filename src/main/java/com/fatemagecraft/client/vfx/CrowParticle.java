package com.fatemagecraft.client.vfx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * One of the crows the Excarnation Rite brings down on what a Black Key pierced: it circles the
 * target, wings beating, sinking as it goes, then stoops onto it. Spawned with a count of zero, so
 * its "velocity" is the offset to the centre it circles (see {@code MagicFx.crows}).
 */
public class CrowParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final double cx, cy, cz;
    private final double radius, turn, sink;
    private final int flap;
    private double angle;

    protected CrowParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                           SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, 0, 0, 0, sprites.first());
        this.sprites = sprites;
        this.cx = x + dx;
        this.cy = y + dy;
        this.cz = z + dz;
        this.radius = Math.max(0.6, Math.hypot(dx, dz));
        this.angle = Math.atan2(-dz, -dx);
        this.turn = (random.nextBoolean() ? 1 : -1) * Mth.nextDouble(random, 0.16, 0.26);
        this.sink = (y - cy) / 40;
        this.flap = random.nextInt(4);
        this.lifetime = Mth.nextInt(random, 32, 44);
        this.quadSize = Mth.nextFloat(random, 0.28f, 0.38f);
        this.gravity = 0;
        this.hasPhysics = false;
        setSprite(sprites.get(flap, 3));
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        float t = age / (float) lifetime;
        angle += turn * (1 + t);                       // tighter and faster as it closes in
        double r = t < 0.7f ? radius : radius * Math.max(0.15, 1 - (t - 0.7f) / 0.3f);
        double y = t < 0.7f ? this.y - sink : Mth.lerp((t - 0.7f) / 0.3f, this.y, cy);
        setPos(cx + Math.cos(angle) * r, y, cz + Math.sin(angle) * r);
        setSprite(sprites.get((age / 2 + flap) % 4, 3));
        alpha = t > 0.85f ? 1 - (t - 0.85f) / 0.15f : Math.min(1f, age / 3f);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType o, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            return new CrowParticle(level, x, y, z, xd, yd, zd, sprites, random);
        }
    }
}
