package com.fatemagecraft.vampire;

import com.fatemagecraft.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** A Dead Apostle's lair: one piece, see {@link LairPiece}. */
public class LairStructure extends Structure {
    public static final MapCodec<LairStructure> CODEC = simpleCodec(LairStructure::new);

    public LairStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder ->
                builder.addPiece(new LairPiece(context.random(), context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ())));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.LAIR.get();
    }
}
