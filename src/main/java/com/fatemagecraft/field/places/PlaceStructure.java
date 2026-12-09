package com.fatemagecraft.field.places;

import com.fatemagecraft.registry.ModStructures;
import com.fatemagecraft.util.GroundedPiece;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** One of the canon Workshops ({@link PlacePiece}), named by the structure JSON's {@code place}. */
public class PlaceStructure extends Structure {
    public enum Place implements StringRepresentable {
        TOHSAKA_RESIDENCE("tohsaka_residence"), GARAN_NO_DOU("garan_no_dou"), ISELMA("twin_towers_of_iselma"), ADRA("adra_castle"),
        RYUUDOU_TEMPLE("ryuudou_temple"), EINZBERN_CASTLE("einzbern_castle"), OGAWA_APARTMENT("ogawa_apartment");

        public static final Codec<Place> CODEC = StringRepresentable.fromEnum(Place::values);
        private final String name;

        Place(String name) { this.name = name; }

        public PlacePiece piece(RandomSource random, int west, int north) {
            return switch (this) {
                case TOHSAKA_RESIDENCE -> new TohsakaResidencePiece(random, west, north);
                case GARAN_NO_DOU -> new GaranNoDouPiece(random, west, north);
                case ISELMA -> new IselmaPiece(random, west, north);
                case ADRA -> new AdraCastlePiece(random, west, north);
                case RYUUDOU_TEMPLE -> new RyuudouTemplePiece(random, west, north);
                case EINZBERN_CASTLE -> new EinzbernCastlePiece(random, west, north);
                case OGAWA_APARTMENT -> new OgawaApartmentPiece(random, west, north);
            };
        }

        @Override
        public String getSerializedName() { return name; }
    }

    public static final MapCodec<PlaceStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
            Place.CODEC.fieldOf("place").forGetter(s -> s.place)).apply(i, PlaceStructure::new));

    private final Place place;

    public PlaceStructure(StructureSettings settings, Place place) {
        super(settings);
        this.place = place;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return GroundedPiece.stub(context, place.piece(context.random(), context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ()));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.CANON_WORKSHOP.get();
    }
}
