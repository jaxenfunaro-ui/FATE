package com.fatemagecraft.matou;

import com.fatemagecraft.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** The Matou residence: one piece, see {@link MatouHousePiece}. */
public class MatouHouseStructure extends Structure {
    public static final MapCodec<MatouHouseStructure> CODEC = simpleCodec(MatouHouseStructure::new);

    public MatouHouseStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return com.fatemagecraft.util.GroundedPiece.stub(context, new MatouHousePiece(context.random(), context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ()));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MATOU_HOUSE.get();
    }
}
