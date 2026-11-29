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

/** The Rail Zeppelin (Phase 8): its structure type and its one piece. */
public final class ModStructures {
    private ModStructures() {}

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, FateMagecraft.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, FateMagecraft.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<RailZeppelinStructure>> RAIL_ZEPPELIN =
            TYPES.register("rail_zeppelin", () -> () -> RailZeppelinStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RAIL_ZEPPELIN_PIECE =
            PIECES.register("rail_zeppelin", () -> (StructurePieceType.ContextlessType) RailZeppelinPiece::new);

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        PIECES.register(modBus);
    }
}
