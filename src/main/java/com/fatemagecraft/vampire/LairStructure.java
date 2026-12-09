package com.fatemagecraft.vampire;

import com.fatemagecraft.registry.ModStructures;
import com.fatemagecraft.util.GroundedPiece;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A Dead Apostle's lair ({@link LairPiece}) and, round it, the hamlet it farms: "most Dead Apostles
 * choose their hiding place close to or in a human city, town or village ... for them a city or a
 * village is nothing more than a farm" (TYPE-MOON wiki, "Dead Apostle"). The hamlet's three
 * cottages ({@link LairCottagePiece}) and where they stand are gap-fills; each is set on its own
 * ground, and one whose ground is a cliff or under water is left out.
 */
public class LairStructure extends Structure {
    public static final MapCodec<LairStructure> CODEC = simpleCodec(LairStructure::new);

    /** The cottages' north-west corners from the keep's: west, east and south of it, a lane's width off. */
    static final int[][] COTTAGES = {{-13, 2}, {LairPiece.SIZE + 7, 5}, {3, LairPiece.SIZE + 7}};

    public LairStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX(), z = context.chunkPos().getMinBlockZ();
        LairPiece lair = new LairPiece(context.random(), x, z);
        if (!GroundedPiece.plant(context, lair)) return Optional.empty();
        List<StructurePiece> pieces = new ArrayList<>(List.of(lair));
        for (int[] c : COTTAGES) {
            LairCottagePiece cottage = new LairCottagePiece(context.random(), x + c[0], z + c[1]);
            if (GroundedPiece.plant(context, cottage)) pieces.add(cottage);
        }
        return Optional.of(new GenerationStub(lair.getBoundingBox().getCenter(), builder -> pieces.forEach(builder::addPiece)));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.LAIR.get();
    }
}
