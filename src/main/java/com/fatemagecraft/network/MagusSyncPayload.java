package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server → owning client: full {@link MagusData} snapshot for the HUD and client-side prediction. */
public record MagusSyncPayload(MagusData data) implements CustomPacketPayload {
    public static final Type<MagusSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "magus_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MagusSyncPayload> STREAM_CODEC =
            MagusData.STREAM_CODEC.map(MagusSyncPayload::new, MagusSyncPayload::data);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
