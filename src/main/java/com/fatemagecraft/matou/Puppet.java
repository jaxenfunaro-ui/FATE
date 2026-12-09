package com.fatemagecraft.matou;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A creature moved by a Matou worm (see {@link Puppets}).
 *
 * @param master  the puppeteer's UUID, or "" for none
 * @param corpse  a dead body moved by a spine worm, rather than a living one bound by an implanted worm
 * @param expires game time a corpse falls apart, or 0 for never
 */
public record Puppet(String master, boolean corpse, long expires) {
    public static final Puppet NONE = new Puppet("", false, 0);

    public static final MapCodec<Puppet> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.optionalFieldOf("master", "").forGetter(Puppet::master),
            Codec.BOOL.optionalFieldOf("corpse", false).forGetter(Puppet::corpse),
            Codec.LONG.optionalFieldOf("expires", 0L).forGetter(Puppet::expires)
    ).apply(i, Puppet::new));

    public boolean bound() { return !master.isEmpty(); }
}
