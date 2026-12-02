package com.fatemagecraft.association;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A player's standing with the Mage's Association (Phase 11), saved and kept through death.
 *
 * @param rank       ordinal of {@link MagusRank}
 * @param registered game time of the Color Card Invitation; 0 for an outsider
 */
public record AssociationState(int rank, long registered) {
    public static final AssociationState OUTSIDER = new AssociationState(0, 0);

    public static final MapCodec<AssociationState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("rank", 0).forGetter(AssociationState::rank),
            Codec.LONG.optionalFieldOf("registered", 0L).forGetter(AssociationState::registered)
    ).apply(i, AssociationState::new));

    public MagusRank magusRank() { return MagusRank.of(rank); }
    public boolean member() { return rank > 0; }
    public AssociationState withRank(MagusRank r) { return new AssociationState(r.ordinal(), registered); }
}
