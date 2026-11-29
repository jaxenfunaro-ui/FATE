package com.fatemagecraft.network;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Throttled server → client sync. Od and Mana change by tiny amounts every tick; sending a packet
 * per tick would be wasteful, so dirty data is flushed at most every {@value #INTERVAL} ticks.
 * Discrete events (toggle, crest graft, commands) call {@link #sendNow}.
 */
public final class MagusSync {
    private MagusSync() {}

    private static final int INTERVAL = 5;

    public static void tick(ServerPlayer player, MagusData data) {
        if (player.tickCount % INTERVAL != 0) return;
        if (data.consumeDirty()) send(player, data);
        // Watchers see the circuits on this player's body; the attachment syncs only when it changes.
        var look = com.fatemagecraft.magus.circuit.CircuitLook.of(data);
        if (!look.equals(player.getData(ModAttachments.CIRCUIT_LOOK))) player.setData(ModAttachments.CIRCUIT_LOOK, look);
    }

    public static void sendNow(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        data.consumeDirty();
        send(player, data);
    }

    /** Skips connections that never negotiated our channel (fake players, test mocks). */
    private static void send(ServerPlayer player, MagusData data) {
        if (player.connection == null || !player.connection.hasChannel(MagusSyncPayload.TYPE)) return;
        PacketDistributor.sendToPlayer(player, new MagusSyncPayload(data));
    }
}
