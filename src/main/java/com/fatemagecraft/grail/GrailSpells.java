package com.fatemagecraft.grail;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The Command Spells not on any Master's hand, kept on the overworld (TYPE-MOON wiki, "Command Spell"):
 * "Lost Command Spells are reclaimed by the Holy Grail during the Holy Grail War and can be redistributed";
 * those "left after the Holy Grail War ... are amassed in the hands of the supervisor".
 *
 * @param reclaimed taken back by the Grail, waiting for a new contract
 * @param overseer  in the Overseer's keeping
 */
public record GrailSpells(int reclaimed, int overseer) {
    public static final GrailSpells NONE = new GrailSpells(0, 0);

    public static final MapCodec<GrailSpells> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("reclaimed", 0).forGetter(GrailSpells::reclaimed),
            Codec.INT.optionalFieldOf("overseer", 0).forGetter(GrailSpells::overseer)
    ).apply(i, GrailSpells::new));

    public GrailSpells withReclaimed(int n) { return new GrailSpells(n, overseer); }
    public GrailSpells withOverseer(int n) { return new GrailSpells(reclaimed, n); }
}
