package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.association.Admission;
import com.fatemagecraft.association.AssociationClerk;
import com.fatemagecraft.association.BranchChapterPiece;
import com.fatemagecraft.association.MagusRank;
import com.fatemagecraft.association.Promotion;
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
        TESTS.register("association_promotion", () -> TestArena.arena(AssociationGameTests::promotion));
        TESTS.register("association_departments", () -> TestArena.arena(AssociationGameTests::departments));
        TESTS.register("association_patents", () -> TestArena.arena(AssociationGameTests::patents));
        TESTS.register("sealing_designation", () -> TestArena.arena(AssociationGameTests::sealingDesignation));
        TESTS.register("heretic_bounties", () -> TestArena.arena(AssociationGameTests::hereticBounties));
        TESTS.register("clock_tower_campus", () -> TestArena.arena(AssociationGameTests::campus));
        TESTS.register("clock_tower_town", () -> TestArena.arena(AssociationGameTests::town));
        TESTS.register("albion_bubble", () -> TestArena.arena(AssociationGameTests::albionBubble));
        TESTS.register("albion_tomb", () -> TestArena.arena(AssociationGameTests::albionTomb));
        TESTS.register("od_vena_labyrinth", () -> TestArena.arena(AssociationGameTests::odVenaLabyrinth));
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

    private static void learn(MagusData d, int n) {
        for (int i = 0; i < n; i++) d.learn(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "study_" + i));
    }

    private static void promotion(GameTestHelper h) {
        ServerPlayer p = magus(h, true);
        MagusData d = ModAttachments.get(p);
        d.setElements(java.util.Set.of(com.fatemagecraft.magus.Element.FIRE));
        learn(d, 4);
        h.assertTrue(Admission.invite(p), "admitted by exam");
        Promotion.review(p);
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.COUNT, "four crafts make a Count");

        learn(d, 12);
        h.assertTrue(!Promotion.missing(p, MagusRank.CAUSE).isEmpty(), "Cause needs a Magecraft of one's own");
        Promotion.review(p);
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.COUNT, "so no Cause without it");
        d.setCrest(new MagicCrest(3, "Test", List.of(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "study_0")), 0));
        Promotion.review(p);
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.CAUSE, "a stabilized formula makes a Cause");

        Promotion.review(p);
        h.assertTrue(Admission.state(p).rebirth() > 0 && p.getHealth() == 1f && Admission.state(p).magusRank() == MagusRank.CAUSE,
                "Pride begins with the ceremony's death, not the rank");
        Promotion.review(p);
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.CAUSE, "no promotion while it is under way");
        p.setData(ModAttachments.ASSOCIATION, Admission.state(p).withRebirth(h.getLevel().getGameTime()));
        Promotion.tick(p);
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.PRIDE && Admission.state(p).rebirth() == 0
                && p.getHealth() == p.getMaxHealth(), "and ends in rebirth as a Pride");

        d.setCrest(new MagicCrest(6, "Test", List.of(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "study_0")), 0));
        d.setCircuitQuality(2.0f);
        Promotion.review(p);
        String lesser = Admission.state(p).color();
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.BRAND && List.of("orange", "purple", "green", "black").contains(lesser),
                "a Brand, with a lesser Color: " + lesser);

        d.setCrest(new MagicCrest(MagicCrest.MAX_TIER, "Test", List.of(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "study_0")), 0));
        d.setCircuitQuality(2.5f);
        h.assertTrue(!Promotion.missing(p, MagusRank.GRAND).isEmpty(), "Grand needs a feat beyond ordinary magi");
        d.learn(com.fatemagecraft.projection.ProjectionRegistry.UBW_CRAFT.get().id());
        Promotion.review(p);
        h.assertTrue(Admission.state(p).fes(), "a Reality Marble earns Fes");
        Promotion.review(p);
        h.assertTrue(Admission.state(p).magusRank() == MagusRank.GRAND && Admission.state(p).color().equals("red"),
                "a fire magus at Grand takes Red: " + Admission.state(p).color());
        h.succeed();
    }

    private static void departments(GameTestHelper h) {
        ServerPlayer p = magus(h, true);
        learn(ModAttachments.get(p), Admission.EXAM_CRAFTS);
        Admission.invite(p);
        var jewel = com.fatemagecraft.registry.ModMagecraft.JEWEL_BURST.get();
        var gandr = com.fatemagecraft.registry.ModMagecraft.GANDR.get();
        h.assertTrue(com.fatemagecraft.association.Department.of(p) == com.fatemagecraft.association.Department.GENERAL_FUNDAMENTALS
                && com.fatemagecraft.association.Department.studyFactor(p, false) > 1f, "everyone begins in General Fundamentals, which speeds study");
        var mineralogy = com.fatemagecraft.association.Department.MINERALOGY;
        h.assertTrue(!com.fatemagecraft.association.Enrollment.enroll(p, mineralogy), "a Frame cannot leave it yet");
        p.setData(ModAttachments.ASSOCIATION, Admission.state(p).withRank(MagusRank.COUNT));
        h.assertTrue(!com.fatemagecraft.association.Enrollment.enroll(p, mineralogy), "enrollment is at a clerk's desk");
        h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.ASSOCIATION_CLERK.get(), new BlockPos(2, 1, 0));
        h.assertTrue(com.fatemagecraft.association.Enrollment.enroll(p, mineralogy)
                && com.fatemagecraft.association.Department.of(p) == mineralogy, "a Count enrolls in Mineralogy at the desk");
        h.assertTrue(com.fatemagecraft.association.Department.costFactor(p, jewel) < 1f
                && com.fatemagecraft.association.Department.costFactor(p, gandr) == 1f, "jewels come cheaper to a mineralogist, Gandr does not");
        h.assertTrue(com.fatemagecraft.association.Enrollment.enroll(p, com.fatemagecraft.association.Department.INDIVIDUAL_FUNDAMENTALS)
                && com.fatemagecraft.association.Department.costFactor(p,
                com.fatemagecraft.registry.ModMagecraft.ORIGIN_BULLET.get()) < 1f, "faculties can be switched; Individual Fundamentals favours Origin crafts");
        com.fatemagecraft.association.Enrollment.enroll(p, com.fatemagecraft.association.Department.MODERN_MAGECRAFT_THEORY);
        h.assertTrue(com.fatemagecraft.association.Department.engraveDiscount(p) == 1, "Modern Magecraft Theory engraves for a level less");
        h.succeed();
    }

    private static void patents(GameTestHelper h) {
        Identifier jewel = com.fatemagecraft.registry.ModMagecraft.JEWEL_BARRIER.get().id();
        ServerPlayer a = magus(h, true), b = magus(h, true);
        for (ServerPlayer p : new ServerPlayer[]{a, b}) {
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            learn(ModAttachments.get(p), Admission.EXAM_CRAFTS);
            Admission.invite(p);
            ModAttachments.get(p).setCrest(new MagicCrest(1, "Test", List.of(jewel), 0));
            p.getInventory().clearContent();
        }
        h.assertTrue(!com.fatemagecraft.association.Patents.file(a, jewel), "filing is done at a clerk's desk");
        h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.ASSOCIATION_CLERK.get(), new BlockPos(2, 1, 0));
        h.assertTrue(!com.fatemagecraft.association.Patents.file(a, jewel), "and costs a fee");
        a.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, com.fatemagecraft.association.Patents.FEE));
        h.assertTrue(com.fatemagecraft.association.Patents.file(a, jewel) && a.getInventory().countItem(net.minecraft.world.item.Items.EMERALD) == 0,
                "the fee paid, the formula is licensed");
        b.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, com.fatemagecraft.association.Patents.FEE));
        h.assertTrue(!com.fatemagecraft.association.Patents.file(b, jewel), "one holder per formula");

        com.fatemagecraft.association.Patents.onUse(a, jewel);
        com.fatemagecraft.association.Patents.onUse(b, jewel);
        com.fatemagecraft.association.Patents.onUse(b, jewel);
        h.assertTrue(com.fatemagecraft.association.Patents.collect(a) == 2, "others' chants pay royalties, the holder's own do not");
        h.assertTrue(com.fatemagecraft.association.Patents.collect(a) == 0, "paid once");
        // the spheres: a chant a branch observes is owed, one no sphere sees is not; the holder's own never
        var branch = java.util.Optional.of(b.blockPosition());
        h.assertTrue(com.fatemagecraft.association.Luxcarta.onChant(b, jewel, branch), "a branch's sphere observes the chant");
        h.assertTrue(!com.fatemagecraft.association.Luxcarta.onChant(b, jewel, java.util.Optional.empty()), "unseen, nothing is owed");
        h.assertTrue(!com.fatemagecraft.association.Luxcarta.onChant(a, jewel, branch), "nor for the holder's own chant");
        h.assertTrue(com.fatemagecraft.association.Luxcarta.observer(h.getLevel(), b.blockPosition()).isEmpty(), "no branch stands near the test");
        h.assertTrue(com.fatemagecraft.association.Patents.collect(a) == 1, "the observed chant pays its royalty");
        a.setData(ModAttachments.ASSOCIATION, Admission.state(a).withRoyaltyDay(Admission.state(a).royaltyDay() - 30));
        h.assertTrue(com.fatemagecraft.association.Patents.collect(a) == com.fatemagecraft.association.Patents.MAX_DAYS,
                "a day's royalty for each day, a week at most");
        ModAttachments.get(a).setCrest(null);
        h.assertTrue(Promotion.missing(a, MagusRank.CAUSE).stream().noneMatch(c -> c.getString().contains("formula")),
                "a patent stands for a Magecraft of one's own");
        h.succeed();
    }

    private static void sealingDesignation(GameTestHelper h) {
        ServerPlayer p = magus(h, true);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        MagusData d = ModAttachments.get(p);
        d.learn(com.fatemagecraft.projection.ProjectionRegistry.UBW_CRAFT.get().id());
        h.assertTrue(com.fatemagecraft.association.SealingDesignation.gifts(p) == 1, "a Reality Marble alone is one gift");
        d.setCrest(new MagicCrest(MagicCrest.MAX_TIER, "Test", List.of(), 0));
        h.assertTrue(com.fatemagecraft.association.SealingDesignation.gifts(p) == com.fatemagecraft.association.SealingDesignation.GIFTS,
                "a crest at its last tier is another");
        com.fatemagecraft.association.SealingDesignation.designate(p);
        h.assertTrue(com.fatemagecraft.association.SealingDesignation.designated(p) && !com.fatemagecraft.association.SealingDesignation.hermit(p),
                "designated, and outside any Workshop a Philosopher");

        var enforcer = h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.ENFORCER.get(), new BlockPos(3, 1, 3));
        var heretic = h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.HERETIC_MAGUS.get(), new BlockPos(1, 1, 3));
        ServerPlayer plain = magus(h, true);
        h.assertTrue(com.fatemagecraft.association.Enforcer.isQuarry(p, h.getLevel()), "Enforcers hunt a Philosopher");
        h.assertTrue(com.fatemagecraft.association.Enforcer.isQuarry(heretic, h.getLevel()), "and heretic magi");
        h.assertTrue(!com.fatemagecraft.association.Enforcer.isQuarry(plain, h.getLevel()) && !com.fatemagecraft.association.Enforcer.isQuarry(enforcer, h.getLevel()),
                "not ordinary magi, nor each other");
        h.assertTrue(com.fatemagecraft.association.SealingDesignation.dispatch(p) == com.fatemagecraft.association.SealingDesignation.SQUAD,
                "a squad is dispatched");

        h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.ASSOCIATION_CLERK.get(), new BlockPos(2, 1, 0));
        p.getInventory().clearContent();
        h.assertTrue(!com.fatemagecraft.association.SealingDesignation.revoke(p), "lifting the seal takes a contribution");
        p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, com.fatemagecraft.association.SealingDesignation.REVOKE_FEE));
        h.assertTrue(com.fatemagecraft.association.SealingDesignation.revoke(p) && !com.fatemagecraft.association.SealingDesignation.designated(p),
                "and the contribution lifts it");
        h.succeed();
    }

    private static void hereticBounties(GameTestHelper h) {
        ServerPlayer p = magus(h, true);
        p.getInventory().clearContent();
        p.getInventory().add(com.fatemagecraft.item.MagicCrestItem.of(new MagicCrest(2, com.fatemagecraft.association.HereticMagus.LINEAGE, List.of(), 0)));
        p.getInventory().add(com.fatemagecraft.item.MagicCrestItem.of(new MagicCrest(3, "Archibald", List.of(), 0)));
        h.assertTrue(com.fatemagecraft.association.Bounties.turnIn(p) == 2 * com.fatemagecraft.association.Bounties.PER_TIER,
                "a heretic's crest is bought back by its tier");
        h.assertTrue(p.getInventory().countItem(com.fatemagecraft.registry.ModItems.MAGIC_CREST.get()) == 1, "an honest family's crest is not taken");

        h.succeed();
    }

    private static void campus(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        var piece = new com.fatemagecraft.association.CampusPiece(level.getRandom(), o.getX(), o.getZ());
        var bb = piece.getBoundingBox();
        // a piece this size spans several chunks: build it chunk by chunk, as world generation does
        for (int cx = bb.minX() >> 4; cx <= bb.maxX() >> 4; cx++)
            for (int cz = bb.minZ() >> 4; cz <= bb.maxZ() >> 4; cz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(cx, cz);
                var box = new net.minecraft.world.level.levelgen.structure.BoundingBox(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), level.getMaxY(), chunk.getMaxBlockZ());
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), box, chunk, o);
            }
        bb = piece.getBoundingBox();
        h.assertTrue(level.getEntitiesOfClass(AssociationClerk.class, AABB.of(bb)).size() == 2, "clerks keep the registry desk and the records hall");
        int gold = 0, faces = 0, shelves = 0, bars = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bb.minX(), bb.minY() - 8, bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var b = level.getBlockState(pos);
            if (b.is(Blocks.GOLD_BLOCK)) gold++;
            if (b.is(Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE))) faces++;
            if (b.is(Blocks.BOOKSHELF)) shelves++;
            if (b.is(Blocks.IRON_BARS)) bars++;
        }
        h.assertTrue(faces == 80 && gold == 106, "four clock faces with gilded rims, gilt pinnacles and dormers, and the finial: " + faces + "/" + gold);
        h.assertTrue(shelves > 100 && bars == 25, "the records, and the sealed shaft: " + shelves + "/" + bars);
        h.assertTrue(com.fatemagecraft.association.Campus.repels(ModAttachments.get(magus(h, false)))
                && !com.fatemagecraft.association.Campus.repels(ModAttachments.get(magus(h, true))), "the Bounded Field turns away ordinary people, not magi");
        h.succeed();
    }

    /**
     * The college town round the quad: its pieces do not overlap, and built (well away from the
     * other tests, it is 125 blocks across) the library holds its stacks, the dining hall the twelve
     * Departments' banners, and the houses their beds.
     */
    private static void town(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2)).offset(0, 0, 4000);
        List<net.minecraft.world.level.levelgen.structure.StructurePiece> pieces = new java.util.ArrayList<>();
        com.fatemagecraft.association.CampusStructure.layout(pieces::add, o.getX(), o.getY(), o.getZ(), net.minecraft.core.Direction.EAST);
        h.assertTrue(pieces.size() == 11, "the quad, the streets and nine buildings: " + pieces.size());
        for (int i = 0; i < pieces.size(); i++)
            for (int j = i + 1; j < pieces.size(); j++) {
                var a = pieces.get(i);
                var b = pieces.get(j);
                boolean streets = a instanceof com.fatemagecraft.association.TownPiece t && t.kind() == com.fatemagecraft.association.TownPiece.Kind.STREETS
                        || b instanceof com.fatemagecraft.association.TownPiece u && u.kind() == com.fatemagecraft.association.TownPiece.Kind.STREETS;
                h.assertTrue(streets || !a.getBoundingBox().intersects(b.getBoundingBox()), "no two buildings overlap: " + a + " / " + b);
            }
        var all = net.minecraft.world.level.levelgen.structure.BoundingBox.encapsulatingBoxes(
                pieces.stream().map(net.minecraft.world.level.levelgen.structure.StructurePiece::getBoundingBox).toList()).orElseThrow();
        for (int cx = all.minX() >> 4; cx <= all.maxX() >> 4; cx++)
            for (int cz = all.minZ() >> 4; cz <= all.maxZ() >> 4; cz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(cx, cz);
                var box = new net.minecraft.world.level.levelgen.structure.BoundingBox(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), level.getMaxY(), chunk.getMaxBlockZ());
                for (var piece : pieces)
                    if (piece.getBoundingBox().intersects(box))
                        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), box, chunk, o);
            }
        int shelves = 0, banners = 0, beds = 0;
        for (var piece : pieces) {
            if (!(piece instanceof com.fatemagecraft.association.TownPiece t)) continue;
            var bb = t.getBoundingBox();
            for (BlockPos pos : BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
                var b = level.getBlockState(pos);
                if (t.kind() == com.fatemagecraft.association.TownPiece.Kind.LIBRARY && b.is(Blocks.BOOKSHELF)) shelves++;
                if (t.kind() == com.fatemagecraft.association.TownPiece.Kind.DINING && b.getBlock() instanceof net.minecraft.world.level.block.WallBannerBlock) banners++;
                if (b.getBlock() instanceof net.minecraft.world.level.block.BedBlock) beds++;
            }
        }
        h.assertTrue(shelves > 300 && banners == 12 && beds > 40, "stacks, banners and beds: " + shelves + "/" + banners + "/" + beds);
        h.succeed();
    }

    private static void albionBubble(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = h.absolutePos(new BlockPos(10, -12, 10));
        int r = com.fatemagecraft.association.AlbionBubble.RADIUS + 2;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r)))
            level.setBlock(p, Blocks.DEEPSLATE.defaultBlockState(), 2);
        h.assertTrue(com.fatemagecraft.association.AlbionBubble.fits(level, c), "a bubble fits in solid rock");
        level.setBlock(c.above(2), Blocks.WATER.defaultBlockState(), 2);
        h.assertTrue(!com.fatemagecraft.association.AlbionBubble.fits(level, c), "but not where water stands");
        level.setBlock(c.above(2), Blocks.DEEPSLATE.defaultBlockState(), 2);

        Vec3 mouth = Vec3.atBottomCenterOf(c.offset(r, -2, 0));
        var bubble = com.fatemagecraft.association.AlbionBubble.open(level, c, mouth, 200);
        int air = 0, bone = 0, barrels = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            var b = level.getBlockState(p);
            if (b.isAir()) air++;
            if (b.is(com.fatemagecraft.registry.ModBlocks.DRAGON_BONE.get())) bone++;
            if (b.is(Blocks.BARREL)) barrels++;
        }
        h.assertTrue(air > 300 && bone > 100 && barrels == 1, "a cavern walled in the dragon's bone, with its cache: " + air + "/" + bone + "/" + barrels);

        ServerPlayer p = magus(h, true);
        p.teleportTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        bubble.collapse();
        h.assertTrue(bubble.isRemoved() && p.position().distanceTo(mouth) < 1, "closing, it sets those inside down at its mouth");
        int left = 0;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-3, -2, -3), c.offset(3, 2, 3)))
            if (level.getBlockState(q).isAir() || level.getBlockState(q).is(Blocks.BARREL)) left++;
        h.assertTrue(left == 0, "and fills back in: " + left);
        h.succeed();
    }

    private static void albionTomb(GameTestHelper h) {
        // the test server loads no datapack dimensions: build Albion's places in the test world instead
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(40, 0, 40));
        // the places reach well past the arena: load their chunks, or the clerks placed there are not seen
        java.util.List<net.minecraft.world.level.ChunkPos> chunks = new java.util.ArrayList<>();
        int x0 = (o.getX() - 32) >> 4, x1 = (o.getX() + 32) >> 4, z0 = (o.getZ() - 32) >> 4, z1 = (o.getZ() + 32) >> 4;
        for (int cx = x0 - 1; cx <= x1 + 1; cx++)          // one ring more: a forced chunk ticks entities only once its neighbours load
            for (int cz = z0 - 1; cz <= z1 + 1; cz++) {
                l.setChunkForced(cx, cz, true);
                l.getChunk(cx, cz);
                if (cx >= x0 && cx <= x1 && cz >= z0 && cz <= z1) chunks.add(new net.minecraft.world.level.ChunkPos(cx, cz));
            }
        com.fatemagecraft.association.AlbionTomb.build(l, o);
        var m = o.offset(com.fatemagecraft.association.AlbionTomb.MAGISFAIR);
        h.assertTrue(l.getBlockState(m.above()).is(com.fatemagecraft.registry.ModBlocks.MAGECRAFT_TABLE.get()), "Criegula stands in Magisfair");
        var heart = o.offset(com.fatemagecraft.association.AlbionTomb.HEART);
        h.assertTrue(l.getBlockState(heart.above(3)).is(Blocks.SHROOMLIGHT) && l.getBlockState(heart.below()).is(Blocks.REINFORCED_DEEPSLATE),
                "the Ancient Heart, in unmarkable walls");
        var obs = o.offset(com.fatemagecraft.association.AlbionTomb.OBSERVATORY);
        h.assertTrue(l.getBlockState(obs.above(8)).is(Blocks.BELL), "the great bell of the Carillon Observatory");
        h.assertTrue(l.getBlockState(o.offset(10, 30, 0)).is(Blocks.LADDER), "a shaft runs down through the layers");

        ServerPlayer p = magus(h, true);
        learn(ModAttachments.get(p), Admission.EXAM_CRAFTS);
        Admission.invite(p);
        h.assertTrue(!com.fatemagecraft.association.AlbionTomb.descend(p), "the way down is from the campus");
        h.assertTrue(!com.fatemagecraft.association.AlbionTomb.ascend(p), "and the way up from below");
        h.succeedWhen(() -> {
            h.assertTrue(chunks.stream().allMatch(l::areEntitiesActuallyLoadedAndTicking), "the places' chunks are loaded");
            int above = l.getEntitiesOfClass(AssociationClerk.class, new AABB(m).inflate(30)).size(),
                    below = l.getEntitiesOfClass(AssociationClerk.class, new AABB(obs).inflate(30)).size();
            h.assertTrue(above == 1 && below == 1, "clerks keep Magisfair and the Observatory: " + above + "/" + below);
        });
    }

    private static void odVenaLabyrinth(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(0, 0, -16)).below(com.fatemagecraft.association.AlbionTomb.LABYRINTH.getY() - 1);
        // the rock it is cut from, and the shaft's corridor beside it (in Albion, buildShaft's)
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-11, 34, -2), o.offset(27, 40, 40))) l.setBlock(q, Blocks.DEEPSLATE.defaultBlockState(), 2);
        for (BlockPos q : BlockPos.betweenClosed(o.offset(8, 36, -1), o.offset(10, 38, 1))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        com.fatemagecraft.association.AlbionTomb.buildLabyrinth(l, o);
        // Od Vena's labyrinth: walk its air from the shaft's landing; it reaches every cell and never leaves the block
        var lab = o.offset(com.fatemagecraft.association.AlbionTomb.LABYRINTH);
        int span = com.fatemagecraft.association.AlbionTomb.SPAN;
        var start = o.offset(com.fatemagecraft.association.AlbionTomb.LABYRINTH_MARK).above();
        java.util.Set<BlockPos> walked = new java.util.HashSet<>(java.util.List.of(start));
        java.util.Deque<BlockPos> todo = new java.util.ArrayDeque<>(walked);
        boolean leaks = false;
        while (!todo.isEmpty()) {
            BlockPos q = todo.pop();
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos n = q.relative(d);
                if (!(l.getBlockState(n).isAir() || l.getBlockState(n).is(Blocks.AMETHYST_CLUSTER)) || !walked.add(n)) continue;   // a dead end's amethyst stands in its cell
                boolean inMaze = n.getX() >= lab.getX() && n.getX() < lab.getX() + span && n.getZ() >= lab.getZ() && n.getZ() < lab.getZ() + span;
                boolean inDoor = n.getX() >= o.getX() + 8 && n.getX() <= o.getX() + 10 && n.getZ() >= o.getZ() - 1 && n.getZ() <= o.getZ() + 3;
                if (!inMaze && !inDoor) leaks = true;
                else todo.push(n);
            }
        }
        int cells = 0;
        for (int i = 0; i < com.fatemagecraft.association.AlbionTomb.CELLS; i++)
            for (int j = 0; j < com.fatemagecraft.association.AlbionTomb.CELLS; j++)
                if (walked.contains(lab.offset(2 + i * com.fatemagecraft.association.AlbionTomb.CELL, 1, 2 + j * com.fatemagecraft.association.AlbionTomb.CELL))) cells++;
        h.assertTrue(!leaks && cells == 81, "Od Vena's labyrinth is sealed and every corridor is reached: " + cells + (leaks ? ", leaks" : ""));
        h.assertTrue(l.getBlockState(lab.offset(0, 2, 5)).isSolidRender() && l.getBlockState(lab.offset(5, 0, 5)).isSolidRender()
                && l.getBlockState(lab.offset(5, com.fatemagecraft.association.AlbionTomb.CELL, 5)).isSolidRender(), "walled, floored and roofed in rock");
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
