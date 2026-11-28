package com.fatemagecraft.network;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ByIdMap;

import java.util.function.IntFunction;

/** Client → server: a chant key was pressed. */
public record ChantPayload(Action action) implements CustomPacketPayload {
    public enum Action {
        /** Start the selected chant, or cancel the one being sung. */
        TOGGLE,
        /** Select the next known chantable craft. */
        NEXT_CRAFT,
        /** Select the next Aria length. */
        NEXT_ARIA;

        private static final IntFunction<Action> BY_ID = ByIdMap.continuous(Action::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Action> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Action::ordinal);
    }

    public static final Type<ChantPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "chant"));
    public static final StreamCodec<ByteBuf, ChantPayload> STREAM_CODEC =
            Action.STREAM_CODEC.map(ChantPayload::new, ChantPayload::action);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
