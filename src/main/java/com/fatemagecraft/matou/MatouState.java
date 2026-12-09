package com.fatemagecraft.matou;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The Crest Worms (刻印虫) a player carries: the Matou Magic Crest, carved into the body.
 *
 * @param crestWorms     worms living in the body (0 = none)
 * @param nerveWorms     of those, the ones merged into the nerves [gap-fill: canon gives no count]
 * @param forcedCircuits circuits the worms forced open, taken back if they are burnt out
 * @param carriedTicks   how long the body has carried them (it decays a little each day)
 * @param pain           ticks of acclimatization pain left
 */
public record MatouState(int crestWorms, int nerveWorms, int forcedCircuits, int carriedTicks, int pain) {
    public static final MatouState NONE = new MatouState(0, 0, 0, 0, 0);

    public static final MapCodec<MatouState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("crest_worms", 0).forGetter(MatouState::crestWorms),
            Codec.INT.optionalFieldOf("nerve_worms", 0).forGetter(MatouState::nerveWorms),
            Codec.INT.optionalFieldOf("forced_circuits", 0).forGetter(MatouState::forcedCircuits),
            Codec.INT.optionalFieldOf("carried_ticks", 0).forGetter(MatouState::carriedTicks),
            Codec.INT.optionalFieldOf("pain", 0).forGetter(MatouState::pain)
    ).apply(i, MatouState::new));

    public boolean carrier() { return crestWorms > 0; }

    public int days() { return carriedTicks / 24000; }

    public MatouState withCarried(int t) { return new MatouState(crestWorms, nerveWorms, forcedCircuits, t, pain); }

    public MatouState withPain(int t) { return new MatouState(crestWorms, nerveWorms, forcedCircuits, carriedTicks, t); }
}
