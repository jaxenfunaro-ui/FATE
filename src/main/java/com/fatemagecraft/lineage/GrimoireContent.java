package com.fatemagecraft.lineage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * Data Component on a written grimoire.
 *
 * @param craft  the Magecraft it records
 * @param author who wrote it ("" for an ancient tome found in ruins)
 * @param ancient a Mystery of a past era: slower to decipher (TYPE-MOON wiki: deciphering a
 *               grimoire is "recreating a Mystery from eras past, and then redefining its meaning
 *               in the current era")
 */
public record GrimoireContent(Identifier craft, String author, boolean ancient) {
    public static final Codec<GrimoireContent> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.fieldOf("craft").forGetter(GrimoireContent::craft),
            Codec.STRING.optionalFieldOf("author", "").forGetter(GrimoireContent::author),
            Codec.BOOL.optionalFieldOf("ancient", false).forGetter(GrimoireContent::ancient)
    ).apply(i, GrimoireContent::new));

    public static final StreamCodec<ByteBuf, GrimoireContent> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, GrimoireContent::craft,
            ByteBufCodecs.STRING_UTF8, GrimoireContent::author,
            ByteBufCodecs.BOOL, GrimoireContent::ancient,
            GrimoireContent::new);
}
