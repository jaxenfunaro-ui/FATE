package com.fatemagecraft.vampire;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

/**
 * A player's place on the Dead Apostles' ladder (Tsukihime Remake ranks, TYPE-MOON wiki "Dead
 * Apostle/Remake").
 *
 * @param rank  0 human; III Undead, IV Nightkin, V Nightmare, VI Dead Apostle
 * @param blood what keeps the body from degenerating, 0 to {@link Vampirism#MAX_BLOOD}
 * @param drunk all the blood ever drunk: what the climb is measured in (a gap-fill for canon's decades)
 * @param sire  the vampire whose blood made this one; empty for the self-made and the freed
 * @param eyed  whether the Mystic Eyes of Enchantment have already been given
 */
public record VampireState(int rank, float blood, float drunk, Optional<UUID> sire, boolean eyed) {
    public static final VampireState HUMAN = new VampireState(0, 0, 0, Optional.empty(), false);

    public static final MapCodec<VampireState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("rank", 0).forGetter(VampireState::rank),
            Codec.FLOAT.optionalFieldOf("blood", 0f).forGetter(VampireState::blood),
            Codec.FLOAT.optionalFieldOf("drunk", 0f).forGetter(VampireState::drunk),
            UUIDUtil.CODEC.optionalFieldOf("sire").forGetter(VampireState::sire),
            Codec.BOOL.optionalFieldOf("eyed", false).forGetter(VampireState::eyed)
    ).apply(i, VampireState::new));

    /** What the owner's client needs for the HUD: rank and blood. The rest stays on the server. */
    public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, VampireState> STREAM_CODEC =
            net.minecraft.network.codec.StreamCodec.composite(
                    net.minecraft.network.codec.ByteBufCodecs.VAR_INT, VampireState::rank,
                    net.minecraft.network.codec.ByteBufCodecs.FLOAT, VampireState::blood,
                    (rank, blood) -> new VampireState(rank, blood, 0, Optional.empty(), false));

    public VampireState withRank(int r) { return new VampireState(r, blood, drunk, sire, eyed); }
    public VampireState withBlood(float b) { return new VampireState(rank, Math.clamp(b, 0f, Vampirism.MAX_BLOOD), drunk, sire, eyed); }
    public VampireState withDrunk(float d) { return new VampireState(rank, blood, d, sire, eyed); }
    public VampireState freed() { return new VampireState(rank, blood, drunk, Optional.empty(), eyed); }
    public VampireState withEyes() { return new VampireState(rank, blood, drunk, sire, true); }
}
