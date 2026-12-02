package com.fatemagecraft.church;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A player's place in the Burial Agency.
 *
 * @param seat  0 outside it; 8 the reserve; 7 won from Ciel; 4, 3, 2 the unnamed seats
 * @param kills Dead Apostles destroyed since joining (a lord counts {@link BurialAgency#LORD_KILLS})
 */
public record AgencyState(int seat, int kills) {
    public static final AgencyState OUTSIDE = new AgencyState(0, 0);

    public static final MapCodec<AgencyState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("seat", 0).forGetter(AgencyState::seat),
            Codec.INT.optionalFieldOf("kills", 0).forGetter(AgencyState::kills)
    ).apply(i, AgencyState::new));

    public boolean member() { return seat > 0; }

    public AgencyState withSeat(int s) { return new AgencyState(s, kills); }

    public AgencyState withKills(int k) { return new AgencyState(seat, k); }
}
