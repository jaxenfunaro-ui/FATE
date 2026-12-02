package com.fatemagecraft.association;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Every patented Magic Formula on the server, kept on the overworld: craft id to its patent.
 *
 * @param patents craft id -> {@link Patent}
 */
public record PatentRegistry(Map<String, Patent> patents) {
    public static final PatentRegistry EMPTY = new PatentRegistry(Map.of());

    /**
     * @param owner the patent holder
     * @param name  their name when they filed, for display
     * @param uses  royalties owed for other magi's chants, not yet collected
     */
    public record Patent(UUID owner, String name, int uses) {
        public static final Codec<Patent> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Patent::owner),
                Codec.STRING.fieldOf("name").forGetter(Patent::name),
                Codec.INT.optionalFieldOf("uses", 0).forGetter(Patent::uses)
        ).apply(i, Patent::new));
    }

    public static final MapCodec<PatentRegistry> MAP_CODEC = Codec.unboundedMap(Codec.STRING, Patent.CODEC)
            .fieldOf("patents").xmap(PatentRegistry::new, PatentRegistry::patents);

    public PatentRegistry with(String craft, Patent p) {
        Map<String, Patent> m = new HashMap<>(patents);
        m.put(craft, p);
        return new PatentRegistry(Map.copyOf(m));
    }
}
