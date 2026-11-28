package com.fatemagecraft.network;

import com.fatemagecraft.magus.circuit.CircuitController;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    private static final String PROTOCOL = "1";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);

        // Client handler is attached in FateMagecraftClient via RegisterClientPayloadHandlersEvent,
        // keeping client classes off the dedicated server.
        registrar.playToClient(MagusSyncPayload.TYPE, MagusSyncPayload.STREAM_CODEC);

        registrar.playToServer(ToggleCircuitsPayload.TYPE, ToggleCircuitsPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        CircuitController.toggle(sp);
                        MagusSync.sendNow(sp);
                    }
                });
    }
}
