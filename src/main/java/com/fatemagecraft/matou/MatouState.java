package com.fatemagecraft.matou;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The Crest Worms (刻印虫) a player carries: the Matou Magic Crest, carved into the body.
 *
 * @param crestWorms worms living in the body (0 = none)
 * @param nerveWorms of those, the ones merged into the nerves [gap-fill: canon gives no count]
 */
public record MatouState(int crestWorms, int nerveWorms) {
    public static final MatouState NONE = new MatouState(0, 0);

    public static final MapCodec<MatouState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("crest_worms", 0).forGetter(MatouState::crestWorms),
            Codec.INT.optionalFieldOf("nerve_worms", 0).forGetter(MatouState::nerveWorms)
    ).apply(i, MatouState::new));

    public boolean carrier() { return crestWorms > 0; }
}
