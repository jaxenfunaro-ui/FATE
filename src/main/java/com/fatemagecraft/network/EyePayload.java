package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → server: open or close your Mystic Eyes ({@link #TOGGLE}), or open the eye slot ({@link #SLOT}). */
public record EyePayload(int action) implements CustomPacketPayload {
    public static final int TOGGLE = 0, SLOT = 1;
    public static final Type<EyePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "eyes"));
    public static final StreamCodec<ByteBuf, EyePayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(EyePayload::new, EyePayload::action);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
