package com.fatemagecraft.projection;

import com.fatemagecraft.FateMagecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** C→S: select the next (+1) or previous (-1) blade in the inner armory, or (0) launch a volley inside Unlimited Blade Works. */
public record ArmoryPayload(int step) implements CustomPacketPayload {
    public static final Type<ArmoryPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "armory"));
    public static final StreamCodec<ByteBuf, ArmoryPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(ArmoryPayload::new, ArmoryPayload::step);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer p, ArmoryPayload payload) {
        if (payload.step() == 0) { UnlimitedBladeWorks.launch(p); return; }
        Armory a = ProjectionRegistry.armory(p);
        if (a.size() == 0) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.armory_empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        Armory next = a.cycle(Integer.signum(payload.step()));
        ProjectionRegistry.setArmory(p, next);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.armory_selected", next.selectedBlade().getHoverName(),
                Math.floorMod(next.selected(), next.size()) + 1, next.size()).withStyle(ChatFormatting.AQUA));
    }
}
