package com.fatemagecraft.projection;

import com.fatemagecraft.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.Heightmap;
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
        return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder ->
                builder.addPiece(new HillOfSwordsPiece(context.random(), context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ())));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.HILL_OF_SWORDS.get();
    }
}
