package com.fatemagecraft.magus.circuit;

import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * What can be seen of a magus's Magic Circuits from outside: whether they are open, the stats that
 * shape the traces, and how hot and how far into a chant they are (in sixteenths, so the synced
 * attachment changes only a few times a second at most).
 */
public record CircuitLook(boolean open, int circuits, float quality, float heat, float chant, boolean overheating) {
    public static final CircuitLook CLOSED = new CircuitLook(false, 0, 1, 0, 0, false);

    public static final StreamCodec<ByteBuf, CircuitLook> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CircuitLook::open,
            ByteBufCodecs.VAR_INT, CircuitLook::circuits,
            ByteBufCodecs.FLOAT, CircuitLook::quality,
            ByteBufCodecs.FLOAT, CircuitLook::heat,
            ByteBufCodecs.FLOAT, CircuitLook::chant,
            ByteBufCodecs.BOOL, CircuitLook::overheating,
            CircuitLook::new);

    public static CircuitLook of(MagusData d) {
        if (!d.isAwakened() || !d.circuitsActive()) return CLOSED;
        float heat = Mth.clamp(d.circuitHeat() / MagusBalance.HEAT_OVERHEAT, 0, 1);
        float chant = d.isChanting() ? d.ariaProgress() / (float) Math.max(1, d.ariaRequired()) : 0;
        return new CircuitLook(true, d.circuitQuantity(), Math.round(d.circuitQuality() * 20) / 20f,
                Math.round(heat * 16) / 16f, Math.round(chant * 16) / 16f, d.isOverheating());
    }
}
