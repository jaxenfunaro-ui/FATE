package com.fatemagecraft.association;

import com.fatemagecraft.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** An External Branch Chapter of the Mage's Association: one piece, see {@link BranchChapterPiece}. */
public class BranchChapterStructure extends Structure {
    public static final MapCodec<BranchChapterStructure> CODEC = simpleCodec(BranchChapterStructure::new);

    public BranchChapterStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return com.fatemagecraft.util.GroundedPiece.stub(context, new BranchChapterPiece(context.random(), context.chunkPos().getMinBlockX(), context.chunkPos().getMinBlockZ()));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.BRANCH_CHAPTER.get();
    }
}
