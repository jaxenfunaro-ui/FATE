package com.fatemagecraft.network;

import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magus.circuit.CircuitController;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    private static final String PROTOCOL = "5";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);

        // Client handler is attached in FateMagecraftClient via RegisterClientPayloadHandlersEvent,
        // keeping client classes off the dedicated server.
        registrar.playToClient(MagusSyncPayload.TYPE, MagusSyncPayload.STREAM_CODEC);
        registrar.playToClient(VfxPayload.TYPE, VfxPayload.STREAM_CODEC);
        registrar.playToClient(OpenTablePayload.TYPE, OpenTablePayload.STREAM_CODEC);
        registrar.playToClient(FamiliarPayloads.ViewThrough.TYPE, FamiliarPayloads.ViewThrough.STREAM_CODEC);
        registrar.playToServer(FamiliarPayloads.Command.TYPE, FamiliarPayloads.Command.STREAM_CODEC, (payload, ctx) -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            switch (payload.action()) {
                case FamiliarPayloads.Command.ORDER -> com.fatemagecraft.familiar.FamiliarService.cycleOrders(sp);
                case FamiliarPayloads.Command.DISMISS -> com.fatemagecraft.familiar.FamiliarService.dismissAll(sp);
                case FamiliarPayloads.Command.SENSES -> {
                    var next = com.fatemagecraft.familiar.FamiliarService.nextSenses(sp, payload.current());
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new FamiliarPayloads.ViewThrough(next == null ? -1 : next.getId()));
                }
                default -> {}
            }
        });

        registrar.playToServer(TableActionPayload.TYPE, TableActionPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer sp)
                        com.fatemagecraft.lineage.LineageService.act(sp, payload.action(), payload.craft().orElse(null));
                });

        registrar.playToServer(ToggleCircuitsPayload.TYPE, ToggleCircuitsPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        CircuitController.toggle(sp);
                        MagusSync.sendNow(sp);
                    }
                });

        registrar.playToServer(ChantPayload.TYPE, ChantPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (!(ctx.player() instanceof ServerPlayer sp)) return;
                    switch (payload.action()) {
                        case TOGGLE -> AriaChant.toggle(sp);
                        case NEXT_CRAFT -> AriaChant.cycleCraft(sp);
                        case NEXT_ARIA -> AriaChant.cycleAria(sp);
                    }
                    MagusSync.sendNow(sp);
                });
    }
}
