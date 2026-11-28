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
        SHOCKWAVE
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
                return new VfxPayload(f.readEnum(Kind.class), f.readVarInt(), readVec(f), readVec(f),
                        f.readInt(), f.readFloat(), f.readVarInt());
            });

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
