package com.fatemagecraft.jewel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.Optional;

/**
 * Data Component on a Magecraft Gem: prana stored by Od infusion, plus an optional pre-inscribed
 * Magecraft. Immutable; replace it on the stack to change it.
 *
 * @param storedOd  prana held, 0..grade capacity (the gem's grade clamps it)
 * @param inscribed id of a {@link com.fatemagecraft.magecraft.Magecraft} bound at a Magecraft Table
 */
public record JewelCharge(float storedOd, Optional<Identifier> inscribed) {
    public static final JewelCharge EMPTY = new JewelCharge(0f, Optional.empty());

    public static final Codec<JewelCharge> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.floatRange(0f, Float.MAX_VALUE).optionalFieldOf("stored_od", 0f).forGetter(JewelCharge::storedOd),
            Identifier.CODEC.optionalFieldOf("inscribed").forGetter(JewelCharge::inscribed)
    ).apply(i, JewelCharge::new));

    public static final StreamCodec<ByteBuf, JewelCharge> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, JewelCharge::storedOd,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), JewelCharge::inscribed,
            JewelCharge::new);

    public JewelCharge withOd(float od) { return new JewelCharge(Math.max(0, od), inscribed); }
    public JewelCharge withInscription(Optional<Identifier> craft) { return new JewelCharge(storedOd, craft); }
}
