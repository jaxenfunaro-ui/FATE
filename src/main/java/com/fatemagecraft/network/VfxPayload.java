package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Server → nearby clients: start a rendered effect (not a particle). The client's VfxRenderer
 * draws it with its own geometry and textures.
 *
 * @param entity   the caster, for effects that follow someone (circle, beam); -1 otherwise
 * @param a        anchor position (shockwave centre)
 * @param b        second point (beam end)
 * @param color    ARGB tint
 * @param size     effect-specific scale (circle radius, shockwave radius)
 * @param duration ticks the effect lasts
 */
public record VfxPayload(Kind kind, int entity, Vec3 a, Vec3 b, int color, float size, int duration) implements CustomPacketPayload {
    public enum Kind {
        /** A magic circle under a chanting magus. */
        CIRCLE,
        /** Stop the caster's circle early (cancelled or broken chant). */
        CIRCLE_STOP,
        /** The Jeweled Sword's beam from the caster's hand to {@code b}. */
        BEAM,
        /** An expanding ring and flash (jewel bursts, barriers). */
        SHOCKWAVE,
        // ---- Mystic Eyes: entity = the target; drawn on it while it lives ----
        /** Flame: Yvette's three overlapping triangles projected on the target before it ignites. */
        FLAME_SIGN,
        /** Distortion: Fujino's red and green spirals at the axis twisting the target. */
        DISTORTION,
        /** Petrification: the target's stone stage ({@code size}, 1..), drawn by its render layer. */
        STONE,
        /** A soft glow over the target in {@code color} (Seeing Emotions, for the seer only). */
        MARK,
        /** Death Perception: the point of death where a blow landed, at {@code a} (the attacker only). */
        DEATH_POINT,
        /** Binding (gap-fill): chain rings closing around the target. */
        CHAINS,
        /** Enchantment (gap-fill): a slow golden ring over a thrall. */
        HALO,
        /** Shadow Tendril (Phase 12): a writhing shadow spear from the caster to {@code b}. */
        TENDRIL,
        /** A holy sword's torrent of light (Excalibur): a broad beam of the given colour from the caster to {@code b}. */
        HOLY_BEAM
    }

    public static final Type<VfxPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "vfx"));

    public static final StreamCodec<ByteBuf, VfxPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                FriendlyByteBuf f = new FriendlyByteBuf(buf);
                f.writeEnum(p.kind);
                f.writeVarInt(p.entity);
                writeVec(f, p.a);
                writeVec(f, p.b);
                f.writeInt(p.color);
                f.writeFloat(p.size);
                f.writeVarInt(p.duration);
            },
            buf -> {
                FriendlyByteBuf f = new FriendlyByteBuf(buf);
                Kind kind = f.readEnum(Kind.class);
                int entity = f.readVarInt();
                Vec3 a = readVec(f), b = readVec(f);
                int color = f.readInt();
                float size = f.readFloat();
                int duration = f.readVarInt();
                // Bound what a server can make the client draw: a beam a billion blocks long, an
                // endless effect or a sky-sized ring would stall or exhaust the client.
                if (!Float.isFinite(size)) size = 1f;
                size = Math.max(0f, Math.min(VfxPayload.MAX_SIZE, size));
                duration = Math.max(1, Math.min(VfxPayload.MAX_DURATION, duration));
                if (!(a.lengthSqr() < Double.MAX_VALUE) || !(b.lengthSqr() < Double.MAX_VALUE)) b = a;
                if (b.distanceToSqr(a) > VfxPayload.MAX_REACH * VfxPayload.MAX_REACH) b = a.add(b.subtract(a).normalize().scale(VfxPayload.MAX_REACH));
                return new VfxPayload(kind, entity, a, b, color, size, duration);
            });

    private static final float MAX_SIZE = 64f;
    private static final int MAX_DURATION = 2400;
    private static final double MAX_REACH = 256;

    private static void writeVec(FriendlyByteBuf f, Vec3 v) {
        f.writeDouble(v.x);
        f.writeDouble(v.y);
        f.writeDouble(v.z);
    }

    private static Vec3 readVec(FriendlyByteBuf f) {
        return new Vec3(f.readDouble(), f.readDouble(), f.readDouble());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
