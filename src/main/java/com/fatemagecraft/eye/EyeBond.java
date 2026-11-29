package com.fatemagecraft.eye;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;
import java.util.UUID;

/**
 * A Mystic Eye item's bond: whose body it has been attuned to (by ritual, transplant or birth),
 * and whether it is artificial (Spiritual Surgery or a Lehrman jewel eye), which the body rejects.
 */
public record EyeBond(Optional<UUID> owner, boolean artificial) {
    public static final EyeBond NONE = new EyeBond(Optional.empty(), false);
    public static final EyeBond ARTIFICIAL = new EyeBond(Optional.empty(), true);

    public static final Codec<EyeBond> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(EyeBond::owner),
            Codec.BOOL.optionalFieldOf("artificial", false).forGetter(EyeBond::artificial)
    ).apply(i, EyeBond::new));

    public static final StreamCodec<ByteBuf, EyeBond> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), EyeBond::owner,
            ByteBufCodecs.BOOL, EyeBond::artificial,
            EyeBond::new);

    public EyeBond attunedTo(UUID player) {
        return new EyeBond(Optional.of(player), artificial);
    }

    public boolean isAttunedTo(UUID player) {
        return owner.filter(player::equals).isPresent();
    }
}
