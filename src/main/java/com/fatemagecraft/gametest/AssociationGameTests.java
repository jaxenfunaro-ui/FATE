package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.association.Admission;
import com.fatemagecraft.association.AssociationClerk;
import com.fatemagecraft.association.BranchChapterPiece;
import com.fatemagecraft.association.MagusRank;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** In-game tests for Phase 11 (the Clock Tower), each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class AssociationGameTests {
    private AssociationGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("association_admission", () -> TestArena.arena(AssociationGameTests::admission));
        TESTS.register("branch_chapter_structure", () -> TestArena.arena(AssociationGameTests::branchChapter));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** A plain awakened magus: average circuits, no crest, no crafts. */
    private static ServerPlayer magus(GameTestHelper h, boolean awakened) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Vec3 at = h.absoluteVec(new Vec3(0.5, 1, 0.5));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        MagusData d = ModAttachments.get(p);
        d.setAwakened(awakened);
        d.setCircuitQuality(1.0f);
        d.setCrest(null);
        for (Identifier c : List.copyOf(d.knownCrafts())) d.forget(c);
        return p;
    }

    private static void admission(GameTestHelper h) {
        ServerPlayer plain = magus(h, false);
        h.assertTrue(!Admission.invite(plain) && !Admission.state(plain).member(), "an ordinary person is not registered");

        ServerPlayer p = magus(h, true);
        MagusData d = ModAttachments.get(p);
        h.assertTrue(Admission.route(d).isEmpty() && !Admission.invite(p), "a magus with nothing to show fails the exam");
        for (int i = 0; i < Admission.EXAM_CRAFTS; i++) d.learn(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "exam_" + i));
        h.assertTrue(Admission.route(d).equals(Optional.of(Admission.Route.EXAM)), "enough crafts pass the exam");
        h.assertTrue(Admission.invite(p), "the Color Card Invitation admits them");
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.FRAME && Admission.state(p).registered() > 0, "registered as a Frame");
        h.assertTrue(!Admission.invite(p) && Admission.state(p).magusRank() == MagusRank.FRAME, "registering twice changes nothing");

        d.setCircuitQuality(Admission.TALENT_QUALITY);
        h.assertTrue(Admission.route(d).equals(Optional.of(Admission.Route.TALENT)), "outstanding circuits bypass the exam");
        d.setCrest(new MagicCrest(1, "Test", List.of(), 0));
        h.assertTrue(Admission.route(d).equals(Optional.of(Admission.Route.LINEAGE)), "a lineage's successor bypasses it first");
        h.succeed();
    }

    private static void branchChapter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        var piece = new BranchChapterPiece(level.getRandom(), o.getX(), o.getZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                piece.getBoundingBox(), net.minecraft.world.level.ChunkPos.containing(o), o);
        var box = AABB.of(piece.getBoundingBox());
        h.assertTrue(level.getEntitiesOfClass(AssociationClerk.class, box).size() == 1, "a clerk keeps the chapter");
        int bells = 0, shelves = 0, pillars = 0;
        var bb = piece.getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var b = level.getBlockState(pos);
            if (b.is(Blocks.BELL)) bells++;
            if (b.is(Blocks.BOOKSHELF)) shelves++;
            if (b.is(Blocks.QUARTZ_PILLAR)) pillars++;
        }
        h.assertTrue(bells == 1 && shelves > 10 && pillars == 20, "bell, records and porch stand: " + bells + "/" + shelves + "/" + pillars);
        h.succeed();
    }
}
