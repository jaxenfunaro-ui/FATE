package com.fatemagecraft.grail;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → server: spend a Command Spell on {@code order} (an {@link CommandSpells.Order} ordinal). */
public record CommandSpellPayload(int order) implements CustomPacketPayload {
    /** Not a Command Spell: the Servant's spirit form and back, free. */
    public static final int TOGGLE_FORM = -1;
    /** Not a Command Spell: release the Servant's Noble Phantasm (the Master pays its magical energy). */
    public static final int RELEASE_NP = -2;
    /** Not a Command Spell: release the Servant's second Noble Phantasm (Artoria's Avalon). */
    public static final int RELEASE_SECOND = -3;
    public static final Type<CommandSpellPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "command_spell"));
    public static final StreamCodec<ByteBuf, CommandSpellPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(CommandSpellPayload::new, CommandSpellPayload::order);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
