package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Familiar orders and sense sharing. */
public final class FamiliarPayloads {
    private FamiliarPayloads() {}

    /** Client → server: 0 cycle orders, 1 dismiss all, 2 share the next familiar's senses (after {@code current}). */
    public record Command(int action, int current) implements CustomPacketPayload {
        public static final int ORDER = 0, DISMISS = 1, SENSES = 2;
        public static final Type<Command> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "familiar_command"));
        public static final StreamCodec<ByteBuf, Command> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Command::action, ByteBufCodecs.INT, Command::current, Command::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: look through this entity (-1: return to your own eyes). */
    public record ViewThrough(int entity) implements CustomPacketPayload {
        public static final Type<ViewThrough> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "view_through"));
        public static final StreamCodec<ByteBuf, ViewThrough> STREAM_CODEC = ByteBufCodecs.INT.map(ViewThrough::new, ViewThrough::entity);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
