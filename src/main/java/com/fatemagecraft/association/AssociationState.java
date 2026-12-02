package com.fatemagecraft.association;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A player's standing with the Mage's Association (Phase 11), saved and kept through death.
 *
 * @param rank       ordinal of {@link MagusRank}
 * @param registered game time of the Color Card Invitation; 0 for an outsider
 * @param fes        holds Fes: Festival, the honorary rank, beside the ladder
 * @param color      the Color Rank title ("red", "black"...), empty if none
 * @param rebirth    game time the Pride ceremony's rebirth completes; 0 when none is under way
 * @param department the {@link Department} id; empty reads as General Fundamentals
 * @param royaltyDay the last game day patent royalties were paid up to
 * @param designated under Sealing Designation
 */
public record AssociationState(int rank, long registered, boolean fes, String color, long rebirth, String department, long royaltyDay, boolean designated) {
    public static final AssociationState OUTSIDER = new AssociationState(0, 0, false, "", 0, "", 0, false);

    public static final MapCodec<AssociationState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("rank", 0).forGetter(AssociationState::rank),
            Codec.LONG.optionalFieldOf("registered", 0L).forGetter(AssociationState::registered),
            Codec.BOOL.optionalFieldOf("fes", false).forGetter(AssociationState::fes),
            Codec.STRING.optionalFieldOf("color", "").forGetter(AssociationState::color),
            Codec.LONG.optionalFieldOf("rebirth", 0L).forGetter(AssociationState::rebirth),
            Codec.STRING.optionalFieldOf("department", "").forGetter(AssociationState::department),
            Codec.LONG.optionalFieldOf("royalty_day", 0L).forGetter(AssociationState::royaltyDay),
            Codec.BOOL.optionalFieldOf("designated", false).forGetter(AssociationState::designated)
    ).apply(i, AssociationState::new));

    public AssociationState(int rank, long registered) { this(rank, registered, false, "", 0, "", 0, false); }

    public MagusRank magusRank() { return MagusRank.of(rank); }
    public boolean member() { return rank > 0; }
    public AssociationState withRank(MagusRank r) { return new AssociationState(r.ordinal(), registered, fes, color, rebirth, department, royaltyDay, designated); }
    public AssociationState withFes() { return new AssociationState(rank, registered, true, color, rebirth, department, royaltyDay, designated); }
    public AssociationState withColor(String c) { return new AssociationState(rank, registered, fes, c, rebirth, department, royaltyDay, designated); }
    public AssociationState withDepartment(Department d) { return new AssociationState(rank, registered, fes, color, rebirth, d.id(), royaltyDay, designated); }
    public AssociationState withRoyaltyDay(long day) { return new AssociationState(rank, registered, fes, color, rebirth, department, day, designated); }
    public AssociationState withDesignated(boolean v) { return new AssociationState(rank, registered, fes, color, rebirth, department, royaltyDay, v); }
    public AssociationState withRebirth(long t) { return new AssociationState(rank, registered, fes, color, t, department, royaltyDay, designated); }
}
