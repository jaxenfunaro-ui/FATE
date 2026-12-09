package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.zeppelin.RailZeppelinPiece;
import com.fatemagecraft.eye.zeppelin.RailZeppelinStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Rail Zeppelin (Phase 8) and the hill of swords (Phase 9): their structure types and pieces. */
public final class ModStructures {
    private ModStructures() {}

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, FateMagecraft.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, FateMagecraft.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<RailZeppelinStructure>> RAIL_ZEPPELIN =
            TYPES.register("rail_zeppelin", () -> () -> RailZeppelinStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RAIL_ZEPPELIN_PIECE =
            PIECES.register("rail_zeppelin", () -> (StructurePieceType.ContextlessType) RailZeppelinPiece::new);
    public static final DeferredHolder<StructureType<?>, StructureType<com.fatemagecraft.projection.HillOfSwordsStructure>> HILL_OF_SWORDS =
            TYPES.register("hill_of_swords", () -> () -> com.fatemagecraft.projection.HillOfSwordsStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> HILL_OF_SWORDS_PIECE =
            PIECES.register("hill_of_swords", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.projection.HillOfSwordsPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<com.fatemagecraft.church.ChurchStructure>> CHURCH =
            TYPES.register("church", () -> () -> com.fatemagecraft.church.ChurchStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CHURCH_PIECE =
            PIECES.register("church", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.church.ChurchPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<com.fatemagecraft.vampire.LairStructure>> LAIR =
            TYPES.register("dead_apostle_lair", () -> () -> com.fatemagecraft.vampire.LairStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> LAIR_PIECE =
            PIECES.register("dead_apostle_lair", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.vampire.LairPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> LAIR_COTTAGE_PIECE =
            PIECES.register("dead_apostle_cottage", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.vampire.LairCottagePiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<com.fatemagecraft.association.BranchChapterStructure>> BRANCH_CHAPTER =
            TYPES.register("branch_chapter", () -> () -> com.fatemagecraft.association.BranchChapterStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> BRANCH_CHAPTER_PIECE =
            PIECES.register("branch_chapter", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.association.BranchChapterPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<com.fatemagecraft.association.CampusStructure>> CAMPUS =
            TYPES.register("clock_tower", () -> () -> com.fatemagecraft.association.CampusStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CAMPUS_PIECE =
            PIECES.register("clock_tower", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.association.CampusPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CAMPUS_TOWN_PIECE =
            PIECES.register("clock_tower_town", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.association.TownPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<com.fatemagecraft.matou.MatouHouseStructure>> MATOU_HOUSE =
            TYPES.register("matou_house", () -> () -> com.fatemagecraft.matou.MatouHouseStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> MATOU_HOUSE_PIECE =
            PIECES.register("matou_house", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.matou.MatouHousePiece::new);

    /** The canon Magical Workshops (Workshops step 7): one structure type, the place named in its JSON. */
    public static final DeferredHolder<StructureType<?>, StructureType<com.fatemagecraft.field.places.PlaceStructure>> CANON_WORKSHOP =
            TYPES.register("canon_workshop", () -> () -> com.fatemagecraft.field.places.PlaceStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TOHSAKA_RESIDENCE_PIECE =
            PIECES.register("tohsaka_residence", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.field.places.TohsakaResidencePiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> GARAN_NO_DOU_PIECE =
            PIECES.register("garan_no_dou", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.field.places.GaranNoDouPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> ISELMA_PIECE =
            PIECES.register("twin_towers_of_iselma", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.field.places.IselmaPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> ADRA_CASTLE_PIECE =
            PIECES.register("adra_castle", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.field.places.AdraCastlePiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RYUUDOU_TEMPLE_PIECE =
            PIECES.register("ryuudou_temple", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.field.places.RyuudouTemplePiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> EINZBERN_CASTLE_PIECE =
            PIECES.register("einzbern_castle", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.field.places.EinzbernCastlePiece::new);
    /** Souren Araya's Ogawa Apartment (Spatial magecraft step 6). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> OGAWA_APARTMENT_PIECE =
            PIECES.register("ogawa_apartment", () -> (StructurePieceType.ContextlessType) com.fatemagecraft.field.places.OgawaApartmentPiece::new);

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        PIECES.register(modBus);
    }
}
