package com.fatemagecraft.eye.zeppelin;

import com.fatemagecraft.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * The Mystic Eye Collection Train, halted in a forest (the user's choice; canon has it running
 * "through the forests of Europe"). One piece: see {@link RailZeppelinPiece}.
 */
public class RailZeppelinStructure extends Structure {
    public static final MapCodec<RailZeppelinStructure> CODEC = simpleCodec(RailZeppelinStructure::new);

    public RailZeppelinStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder ->
                builder.addPiece(new RailZeppelinPiece(context.random(), context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ())));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.RAIL_ZEPPELIN.get();
    }
}
