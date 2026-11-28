package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.lineage.LineageService;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ByIdMap;

import java.util.Optional;

/** Client → server: a button on the Magecraft Table screen. */
public record TableActionPayload(LineageService.Action action, Optional<Identifier> craft) implements CustomPacketPayload {
    private static final StreamCodec<ByteBuf, LineageService.Action> ACTION = ByteBufCodecs.idMapper(
            ByIdMap.continuous(LineageService.Action::ordinal, LineageService.Action.values(), ByIdMap.OutOfBoundsStrategy.ZERO),
            LineageService.Action::ordinal);

    public static final Type<TableActionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "table_action"));
    public static final StreamCodec<ByteBuf, TableActionPayload> STREAM_CODEC = StreamCodec.composite(
            ACTION, TableActionPayload::action,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), TableActionPayload::craft,
            TableActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
