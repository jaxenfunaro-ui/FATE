package com.fatemagecraft.projection;

import com.fatemagecraft.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** The hill of swords: one piece, see {@link HillOfSwordsPiece}. */
public class HillOfSwordsStructure extends Structure {
    public static final MapCodec<HillOfSwordsStructure> CODEC = simpleCodec(HillOfSwordsStructure::new);

    public HillOfSwordsStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return com.fatemagecraft.util.GroundedPiece.stub(context, new HillOfSwordsPiece(context.random(), context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ()));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.HILL_OF_SWORDS.get();
    }
}
