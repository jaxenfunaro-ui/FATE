package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.field.BoundedFieldBlock;
import com.fatemagecraft.field.BoundedFieldMode;
import com.fatemagecraft.field.WorkshopBlockEntity;
import com.fatemagecraft.field.WorkshopService;
import com.fatemagecraft.field.places.AdraCastlePiece;
import com.fatemagecraft.field.places.IselmaPiece;
import com.fatemagecraft.field.places.PlacePiece;
import com.fatemagecraft.field.places.PlaceStructure.Place;
import com.fatemagecraft.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for the canon Magical Workshops (Workshops step 7): each stands, its core there and historical. */
@SuppressWarnings("removal")
public final class PlaceGameTests {
    private PlaceGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("workshop_tohsaka_residence", () -> TestArena.arena(h -> {
            var p = place(h, Place.TOHSAKA_RESIDENCE, 600);
            h.assertTrue(count(h, p, ModBlocks.SUMMONING_CIRCLE.get()) == 1, "the Summoning Circle is drawn in the basement");
            h.assertTrue(p.core().getY() < p.getBoundingBox().minY(), "the Workshop is in the basement");
            h.assertTrue(fields(h, p, ModBlocks.JEWEL_BARRIER.get(), BoundedFieldMode.REPEL) == 4, "a strong Bounded Field of jewels keeps the house");
            claimKeepsAge(h, p);
        }));
        TESTS.register("workshop_garan_no_dou", () -> TestArena.arena(h -> {
            var p = place(h, Place.GARAN_NO_DOU, 500);
            h.assertTrue(fields(h, p, ModBlocks.BOUNDED_FIELD_STONE.get(), BoundedFieldMode.CONCEAL) == 1
                    && fields(h, p, ModBlocks.BOUNDED_FIELD_STONE.get(), BoundedFieldMode.REPEL) == 1, "runes conceal the building and repel visitors");
            h.assertTrue(count(h, p, ModBlocks.DOLL_BENCH.get()) >= 2, "puppets are made on the floors Touko works");
            h.assertTrue(count(h, p, Blocks.IRON_BARS) >= 10, "rebar sticks up from the unfinished top");
            claimKeepsAge(h, p);
        }));
        TESTS.register("workshop_twin_towers_of_iselma", () -> TestArena.arena(h -> {
            var p = place(h, Place.ISELMA, 1500);
            h.assertTrue(count(h, p, Blocks.GOLD_BLOCK) == 1 && count(h, p, Blocks.SEA_LANTERN) == 1, "two towers, the Sun's and the Moon's");
            h.assertTrue(p.core().getY() - p.getBoundingBox().minY() == (IselmaPiece.STORIES - 1) * IselmaPiece.STORY + 1, "the Workshop tops the Tower of the Moon");
            h.assertTrue(count(h, p, Blocks.WATER) > 100, "they stand on a lake's shore");
            claimKeepsAge(h, p);
        }));
        TESTS.register("workshop_adra_castle", () -> TestArena.arena(h -> {
            var p = place(h, Place.ADRA, 2500);
            h.assertTrue(h.getLevel().getBlockState(((AdraCastlePiece) p).circle()).getBlock() == ModBlocks.RITUAL_CIRCLE.get()
                    && fields(h, p, ModBlocks.RITUAL_CIRCLE.get(), BoundedFieldMode.CONCEAL) == 1, "a Bounded Field hides the stair down");
            h.assertTrue(p.core().getY() < p.getBoundingBox().minY(), "Geryon's room lies below");
            h.assertTrue(count(h, p, Blocks.IRON_BLOCK) >= 3 && count(h, p, Blocks.STRIPPED_BIRCH_LOG) >= 3, "angels of iron and of wood");
            h.assertTrue(count(h, p, Blocks.ROSE_BUSH) > 10, "rose bushes in the front garden");
            claimKeepsAge(h, p);
        }));
        TESTS.register("workshop_ryuudou_temple", () -> TestArena.arena(h -> {   // Holy Grail War step 16
            var p = (com.fatemagecraft.field.places.RyuudouTemplePiece) place(h, Place.RYUUDOU_TEMPLE, 3000);
            h.assertTrue(p.core().getY() - p.getBoundingBox().minY() == com.fatemagecraft.field.places.RyuudouTemplePiece.SUMMIT + 2, "the Workshop is in the main hall on the summit");
            h.assertTrue(h.getLevel().getBlockState(p.grail()).getBlock() == ModBlocks.SUMMONING_CIRCLE.get(), "the Greater Grail in the cavern beneath");
            h.assertTrue(h.getLevel().getBlockState(p.grail().above(3)).isAir() && p.grail().getY() < p.getBoundingBox().minY(), "an enormous cavern under the temple");
            h.assertTrue(count(h, p, Blocks.WATER) > 20 && count(h, p, Blocks.BELL) == 1, "the mountainside lake, and the bell");
            claimKeepsAge(h, p);
        }));
        TESTS.register("workshop_einzbern_castle", () -> TestArena.arena(h -> {   // Holy Grail War step 16
            var p = place(h, Place.EINZBERN_CASTLE, 2500);
            h.assertTrue(fields(h, p, ModBlocks.BOUNDED_FIELD_STONE.get(), BoundedFieldMode.ALARM) == 1, "the defensive wall wakes when intruders approach");
            h.assertTrue(count(h, p, ModBlocks.HOMUNCULUS_TANK.get()) == 3, "Illya's workshop: the Einzbern homunculi");
            h.assertTrue(count(h, p, Blocks.BARREL) >= 8, "the wine cellar");
            h.assertTrue(count(h, p, Blocks.LILY_OF_THE_VALLEY) >= 3, "the flowerbed in the cold courtyard");
            claimKeepsAge(h, p);
        }));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** Builds {@code place} at the test's origin; asserts it stands (at least {@code solid} blocks) and its core is there, unclaimed and historical. */
    private static PlacePiece place(GameTestHelper h, Place place, int solid) {
        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        PlacePiece p = place.piece(level.getRandom(), o.getX(), o.getZ());
        p.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                new BoundingBox(o.getX() - 64, level.getMinY(), o.getZ() - 64, o.getX() + 64, level.getMaxY(), o.getZ() + 64),
                ChunkPos.containing(o), o);
        h.assertTrue(count(h, p, null) >= solid, place.getSerializedName() + " stands: " + count(h, p, null));
        h.assertTrue(level.getBlockEntity(p.core()) instanceof WorkshopBlockEntity w && w.owner() == null && w.isHistorical(),
                "its Workshop Core is there, unclaimed and historical");
        return p;
    }

    /** The first magus to claim the core inherits its age. */
    private static void claimKeepsAge(GameTestHelper h, PlacePiece p) {
        var w = (WorkshopBlockEntity) h.getLevel().getBlockEntity(p.core());
        WorkshopService.claim(h.makeMockServerPlayerInLevel(), w);
        h.assertTrue(w.owner() != null && w.isHistorical() && w.age() >= PlacePiece.HISTORICAL, "claimed, it is still historical");
        h.succeed();
    }

    /** Blocks of {@code block} (any non-air when null) in the piece, its cellar included. */
    private static int count(GameTestHelper h, PlacePiece p, Block block) {
        BoundingBox bb = p.getBoundingBox();
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bb.minX(), bb.minY() - 8, bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var s = h.getLevel().getBlockState(pos);
            if (block == null ? !s.isAir() && pos.getY() > bb.minY() : s.is(block)) n++;
        }
        return n;
    }

    private static int fields(GameTestHelper h, PlacePiece p, Block anchor, BoundedFieldMode mode) {
        BoundingBox bb = p.getBoundingBox();
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bb.minX(), bb.minY() - 8, bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var s = h.getLevel().getBlockState(pos);
            if (s.is(anchor) && s.getValue(BoundedFieldBlock.MODE) == mode) n++;
        }
        return n;
    }
}
