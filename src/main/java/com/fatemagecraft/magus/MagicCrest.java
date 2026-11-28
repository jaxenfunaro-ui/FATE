package com.fatemagecraft.magus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Magic Crest (魔術刻印): a family's accumulated Thaumaturgy, inherited and grafted onto the heir.
 * It is a living organ of artificial Magic Circuits that stores completed formulae.
 *
 * <p>Immutable value; used both inside {@link MagusData} and as a Data Component on the
 * crest item when it is removed (e.g. on death).
 *
 * @param tier          generations of refinement, 1..{@link #MAX_TIER}. Higher tiers shorten chants further.
 * @param lineage       family name the crest belongs to (e.g. "Tohsaka", "Archibald").
 * @param storedCrafts  Magecraft ids engraved into the crest; castable at reduced Aria count.
 */
public record MagicCrest(int tier, String lineage, List<Identifier> storedCrafts) {
    public static final int MAX_TIER = 10;

    public static final Codec<MagicCrest> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, MAX_TIER).fieldOf("tier").forGetter(MagicCrest::tier),
            Codec.STRING.fieldOf("lineage").forGetter(MagicCrest::lineage),
            Identifier.CODEC.listOf().optionalFieldOf("stored_crafts", List.of()).forGetter(MagicCrest::storedCrafts)
    ).apply(i, MagicCrest::new));

    public static final StreamCodec<ByteBuf, MagicCrest> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MagicCrest::tier,
            ByteBufCodecs.STRING_UTF8, MagicCrest::lineage,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), MagicCrest::storedCrafts,
            MagicCrest::new);

    public MagicCrest {
        tier = Math.clamp(tier, 1, MAX_TIER);
        storedCrafts = List.copyOf(storedCrafts);
    }

    /**
     * Aria segments shaved off when casting a craft engraved in this crest. A tier-10 crest can
     * reduce a Full Aria to a Single-Action, as Tohsaka-style Gem crafts can be fired instantly.
     */
    public int ariaReduction(Identifier craft) {
        return storedCrafts.contains(craft) ? Math.max(1, tier) : tier / 3;
    }

    public boolean stores(Identifier craft) {
        return storedCrafts.contains(craft);
    }
}
