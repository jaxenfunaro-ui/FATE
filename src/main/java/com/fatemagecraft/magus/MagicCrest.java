package com.fatemagecraft.magus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Magic Crest (魔術刻印): a family's accumulated Thaumaturgy, inherited and grafted onto the heir.
 * It is a living organ of artificial Magic Circuits that stores completed formulae (TYPE-MOON wiki:
 * "an archive of Magecraft capability"; the heir "will be able to cast any spell recorded in the
 * Magic Crest, even if he himself never had the chance to learn it properly").
 *
 * <p>Immutable value; used both inside {@link MagusData} and as a Data Component on the
 * crest item when it is removed (e.g. on death) or split off as a branch.
 *
 * @param tier          generations of refinement, 1..{@link #MAX_TIER}. Higher tiers hold more
 *                      formulae and shorten chants further.
 * @param lineage       family name the crest belongs to (e.g. "Tohsaka", "Archibald").
 * @param storedCrafts  Magecraft ids engraved into the crest; castable by the bearer and sung at
 *                      a reduced Aria count.
 * @param refinement    progress toward the next tier, 0..{@link #refinementNeeded()}.
 */
public record MagicCrest(int tier, String lineage, List<Identifier> storedCrafts, int refinement) {
    public static final int MAX_TIER = 10;

    public static final Codec<MagicCrest> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, MAX_TIER).fieldOf("tier").forGetter(MagicCrest::tier),
            Codec.STRING.fieldOf("lineage").forGetter(MagicCrest::lineage),
            Identifier.CODEC.listOf().optionalFieldOf("stored_crafts", List.of()).forGetter(MagicCrest::storedCrafts),
            Codec.INT.optionalFieldOf("refinement", 0).forGetter(MagicCrest::refinement)
    ).apply(i, MagicCrest::new));

    public static final StreamCodec<ByteBuf, MagicCrest> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MagicCrest::tier,
            ByteBufCodecs.STRING_UTF8, MagicCrest::lineage,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), MagicCrest::storedCrafts,
            ByteBufCodecs.VAR_INT, MagicCrest::refinement,
            MagicCrest::new);

    public MagicCrest {
        tier = Math.clamp(tier, 1, MAX_TIER);
        storedCrafts = List.copyOf(storedCrafts);
        refinement = Math.max(0, refinement);
    }

    public MagicCrest(int tier, String lineage, List<Identifier> storedCrafts) {
        this(tier, lineage, storedCrafts, 0);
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

    /** Formulae the crest can hold: 2 + tier (3 at tier 1, 12 at tier 10). */
    public int capacity() {
        return 2 + tier;
    }

    /** Refinement needed to reach the next tier: 100 × tier. */
    public int refinementNeeded() {
        return 100 * tier;
    }

    public boolean isMaxTier() {
        return tier >= MAX_TIER;
    }

    public MagicCrest withCraft(Identifier craft) {
        List<Identifier> list = new ArrayList<>(storedCrafts);
        if (!list.contains(craft)) list.add(craft);
        return new MagicCrest(tier, lineage, list, refinement);
    }

    /** Adds refinement, rolling over into new tiers (capped at {@link #MAX_TIER}). */
    public MagicCrest refined(int amount) {
        int t = tier, r = refinement + amount;
        while (t < MAX_TIER && r >= 100 * t) {
            r -= 100 * t;
            t++;
        }
        if (t >= MAX_TIER) r = 0;
        return new MagicCrest(t, lineage, storedCrafts, r);
    }

    public MagicCrest withTier(int newTier, int newRefinement) {
        return new MagicCrest(newTier, lineage, storedCrafts, newRefinement);
    }
}
