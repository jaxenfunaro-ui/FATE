package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server → client: open the Magecraft Table's lineage screen. */
public record OpenTablePayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<OpenTablePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "open_table"));
    public static final StreamCodec<ByteBuf, OpenTablePayload> STREAM_CODEC =
            BlockPos.STREAM_CODEC.map(OpenTablePayload::new, OpenTablePayload::pos);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
