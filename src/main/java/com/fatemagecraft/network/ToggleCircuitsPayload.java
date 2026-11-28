package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → server: the player pressed the Circuit Activation key. Carries no data. */
public record ToggleCircuitsPayload() implements CustomPacketPayload {
    public static final ToggleCircuitsPayload INSTANCE = new ToggleCircuitsPayload();
    public static final Type<ToggleCircuitsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "toggle_circuits"));
    public static final StreamCodec<ByteBuf, ToggleCircuitsPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
