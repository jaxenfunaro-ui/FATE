package com.fatemagecraft.network;

import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magus.circuit.CircuitController;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    private static final String PROTOCOL = "8";

    /** Only a living player who is not spectating may work magecraft (no casting from a corpse or as a ghost). */
    public static boolean canAct(ServerPlayer sp) {
        return sp.isAlive() && !sp.isSpectator();
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);

        // Client handler is attached in FateMagecraftClient via RegisterClientPayloadHandlersEvent,
        // keeping client classes off the dedicated server.
        registrar.playToClient(MagusSyncPayload.TYPE, MagusSyncPayload.STREAM_CODEC);
        registrar.playToClient(VfxPayload.TYPE, VfxPayload.STREAM_CODEC);
        registrar.playToClient(OpenTablePayload.TYPE, OpenTablePayload.STREAM_CODEC);
        registrar.playToClient(FamiliarPayloads.ViewThrough.TYPE, FamiliarPayloads.ViewThrough.STREAM_CODEC);
        registrar.playToServer(FamiliarPayloads.Command.TYPE, FamiliarPayloads.Command.STREAM_CODEC, (payload, ctx) -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !canAct(sp)) return;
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

        registrar.playToServer(com.fatemagecraft.projection.ArmoryPayload.TYPE, com.fatemagecraft.projection.ArmoryPayload.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp && canAct(sp)) com.fatemagecraft.projection.ArmoryPayload.handle(sp, payload);
        });
        registrar.playToServer(com.fatemagecraft.grail.CommandSpellPayload.TYPE, com.fatemagecraft.grail.CommandSpellPayload.STREAM_CODEC, (payload, ctx) -> {
            var orders = com.fatemagecraft.grail.CommandSpells.Order.values();
            if (!(ctx.player() instanceof ServerPlayer sp) || !canAct(sp)) return;
            if (payload.order() == com.fatemagecraft.grail.CommandSpellPayload.TOGGLE_FORM) com.fatemagecraft.grail.Servants.toggleForm(sp);
            else if (payload.order() == com.fatemagecraft.grail.CommandSpellPayload.RELEASE_NP) com.fatemagecraft.grail.Servants.releaseNoblePhantasm(sp);
            else if (payload.order() == com.fatemagecraft.grail.CommandSpellPayload.RELEASE_SECOND) com.fatemagecraft.grail.Servants.releaseSecond(sp);
            else if (payload.order() >= 0 && payload.order() < orders.length) com.fatemagecraft.grail.CommandSpells.spend(sp, orders[payload.order()]);
        });
        registrar.playToServer(EyePayload.TYPE, EyePayload.STREAM_CODEC, (payload, ctx) -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !canAct(sp)) return;
            if (payload.action() == EyePayload.TOGGLE) com.fatemagecraft.eye.EyeService.toggle(sp);
            else if (payload.action() == EyePayload.SLOT)
                sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, p) -> new com.fatemagecraft.eye.EyeMenu(id, inv,
                        com.fatemagecraft.eye.EyeMenu.slotFor(p)), net.minecraft.network.chat.Component.translatable("container.fatemagecraft.eyes")));
        });

        registrar.playToServer(TableActionPayload.TYPE, TableActionPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer sp && canAct(sp))
                        com.fatemagecraft.lineage.LineageService.act(sp, payload.action(), payload.craft().orElse(null));
                });

        registrar.playToServer(ToggleCircuitsPayload.TYPE, ToggleCircuitsPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer sp && canAct(sp)) {
                        CircuitController.toggle(sp);
                        MagusSync.sendNow(sp);
                    }
                });

        registrar.playToServer(ChantPayload.TYPE, ChantPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (!(ctx.player() instanceof ServerPlayer sp) || !canAct(sp)) return;
                    switch (payload.action()) {
                        case TOGGLE -> AriaChant.toggle(sp);
                        case NEXT_CRAFT -> AriaChant.cycleCraft(sp);
                        case NEXT_ARIA -> AriaChant.cycleAria(sp);
                    }
                    MagusSync.sendNow(sp);
                });
    }
}
