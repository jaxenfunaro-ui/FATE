package com.fatemagecraft.client.vfx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * One class for all of the mod's particles; each {@link Style} sets lifetime, size, motion, glow
 * and how the Blockbench-painted sprite sheet is used (animated over the lifetime, or one random
 * frame for the whole life, e.g. a glyph or a shard).
 */
public class MagicParticle extends SingleQuadParticle {

    public enum Style {
        //            life    size          grav   fric  glow   anim   physics fadeIn grow
        CIRCUIT_SPARK(6, 10,  0.05f, 0.09f, 0f,    0.85f, true,  true,  false,  false, -0.6f),
        PRANA_MOTE   (12, 24, 0.05f, 0.11f, -0.02f, 0.90f, true, true,  false,  true,  -0.5f),
        GEM_SHARD    (18, 30, 0.04f, 0.08f, 0.7f,  0.96f, true,  false, true,   false, 0f),
        ARIA_GLYPH   (28, 40, 0.07f, 0.11f, -0.012f, 0.92f, true, false, false, true,  0f),
        MERCURY_DROP (14, 24, 0.06f, 0.11f, 0.45f, 0.97f, true,  true,  true,   false, 0f),
        CURSE_SMOKE  (18, 28, 0.10f, 0.18f, -0.03f, 0.90f, false, true, false,  true,  1.2f),
        HEART        (20, 30, 0.08f, 0.12f, -0.02f, 0.90f, false, true,  false,  true,  0f),
        JINX_CLOUD   (24, 36, 0.14f, 0.22f, -0.005f, 0.90f, false, true, false,  true,  0.8f),
        INK_DROP     (14, 22, 0.05f, 0.08f, 0.5f,  0.97f, false, true,  true,   false, 0f),
        STONE_CHIP   (18, 30, 0.05f, 0.09f, 0.7f,  0.96f, false, false, true,   false, 0f),
        FLAME_WISP   (8, 14,  0.08f, 0.14f, -0.04f, 0.90f, true,  true,  false,  false, -0.3f),
        WATER_DROP   (10, 18, 0.05f, 0.09f, 0.4f,  0.96f, false, true,  true,   false, 0f);

        final int minLife, maxLife;
        final float minSize, maxSize, gravity, friction, growth;
        final boolean glow, animated, physics, fadeIn;

        Style(int minLife, int maxLife, float minSize, float maxSize, float gravity, float friction,
              boolean glow, boolean animated, boolean physics, boolean fadeIn, float growth) {
            this.minLife = minLife; this.maxLife = maxLife;
            this.minSize = minSize; this.maxSize = maxSize;
            this.gravity = gravity; this.friction = friction;
            this.glow = glow; this.animated = animated; this.physics = physics; this.fadeIn = fadeIn;
            this.growth = growth;
        }
    }

    private final SpriteSet sprites;
    private final Style style;
    private final float baseSize;
    private final float spin;

    protected MagicParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                            SpriteSet sprites, Style style, RandomSource random) {
        super(level, x, y, z, 0, 0, 0, sprites.first());
        this.sprites = sprites;
        this.style = style;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.lifetime = Mth.nextInt(random, style.minLife, style.maxLife);
        this.baseSize = Mth.nextFloat(random, style.minSize, style.maxSize);
        this.quadSize = baseSize;
        this.gravity = style.gravity;
        this.friction = style.friction;
        this.hasPhysics = style.physics;
        boolean tumbles = style == Style.GEM_SHARD || style == Style.STONE_CHIP;
        this.spin = tumbles ? (random.nextFloat() - 0.5f) * 0.6f : 0f;
        this.roll = random.nextFloat() * Mth.TWO_PI * (tumbles || style == Style.CURSE_SMOKE || style == Style.JINX_CLOUD ? 1 : 0);
        this.oRoll = roll;
        if (style.animated) setSpriteFromAge(sprites);
        else setSprite(sprites.get(random));
        if (style.fadeIn) this.alpha = 0f;
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        float t = age / (float) lifetime;
        if (style.animated) setSpriteFromAge(sprites);
        oRoll = roll;
        roll += spin;
        quadSize = baseSize * Math.max(0.05f, 1f + style.growth * t);
        float fadeOut = t > 0.6f ? 1f - (t - 0.6f) / 0.4f : 1f;
        float fadeIn = style.fadeIn ? Math.min(1f, age / 4f) : 1f;
        alpha = Mth.clamp(fadeIn * fadeOut, 0f, 1f) * (style == Style.CURSE_SMOKE ? 0.85f : 1f);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    @Override
    public int getLightCoords(float partialTick) {
        return style.glow ? 0xF000F0 : super.getLightCoords(partialTick);
    }

    // =====================================================================================
    // Providers
    // =====================================================================================

    /** Tinted styles: the colour comes from the {@link ColorParticleOption}. */
    public record Tinted(SpriteSet sprites, Style style) implements ParticleProvider<ColorParticleOption> {
        @Override
        public Particle createParticle(ColorParticleOption o, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            MagicParticle p = new MagicParticle(level, x, y, z, xd, yd, zd, sprites, style, random);
            // Slight per-particle variation keeps clouds of one colour from looking flat.
            float v = 0.9f + random.nextFloat() * 0.2f;
            p.setColor(Math.min(1f, o.getRed() * v), Math.min(1f, o.getGreen() * v), Math.min(1f, o.getBlue() * v));
            return p;
        }
    }

    /** Untinted styles: the sprite carries its own colours. */
    public record Plain(SpriteSet sprites, Style style) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType o, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            return new MagicParticle(level, x, y, z, xd, yd, zd, sprites, style, random);
        }
    }
}
