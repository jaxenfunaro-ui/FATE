package com.fatemagecraft.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Who holds each True Magic in this world, kept on the overworld. One Magician to a Magic, as in canon;
 * a Magic nobody holds has gone back to the Root.
 */
public record Magicians(Map<TrueMagic, Magician> held) {
    public static final Magicians NONE = new Magicians(Map.of());

    /**
     * @param holder   the Magician
     * @param heir     who the Magic passes to when the Magician dies
     * @param answered the Counter Force has already struck this Magician
     * @param twisted  granted by a tainted Grail, through All the World's Evils (the Third only; an heir inherits it clean)
     */
    public record Magician(UUID holder, Optional<UUID> heir, boolean answered, boolean twisted) {
        public Magician(UUID holder, Optional<UUID> heir, boolean answered) { this(holder, heir, answered, false); }

        public static final Codec<Magician> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("holder").forGetter(Magician::holder),
                UUIDUtil.CODEC.optionalFieldOf("heir").forGetter(Magician::heir),
                Codec.BOOL.optionalFieldOf("answered", false).forGetter(Magician::answered),
                Codec.BOOL.optionalFieldOf("twisted", false).forGetter(Magician::twisted)
        ).apply(i, Magician::new));
    }

    public static final MapCodec<Magicians> MAP_CODEC = Codec.unboundedMap(TrueMagic.CODEC, Magician.CODEC)
            .xmap(Magicians::new, Magicians::held).fieldOf("held");

    public Optional<Magician> of(TrueMagic m) { return Optional.ofNullable(held.get(m)); }

    public Optional<TrueMagic> heldBy(UUID player) {
        return held.entrySet().stream().filter(e -> e.getValue().holder().equals(player)).map(Map.Entry::getKey).findFirst();
    }

    public Magicians with(TrueMagic m, Magician who) {
        EnumMap<TrueMagic, Magician> next = held.isEmpty() ? new EnumMap<>(TrueMagic.class) : new EnumMap<>(held);
        next.put(m, who);
        return new Magicians(Map.copyOf(next));
    }

    public Magicians without(TrueMagic m) {
        if (!held.containsKey(m)) return this;
        EnumMap<TrueMagic, Magician> next = new EnumMap<>(held);
        next.remove(m);
        return new Magicians(Map.copyOf(next));
    }
}
