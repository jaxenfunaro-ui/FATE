package com.fatemagecraft.eye.zeppelin;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import com.fatemagecraft.util.GroundedPiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The halted Rail Zeppelin, after Lord El-Melloi II Case Files (TYPE-MOON wiki "Rail Zeppelin";
 * "Rail Zeppelin schema.jpg" from Volume 4; "Rail Zeppelin anime (version 1).jpg"; the anime's
 * lobby-car still on the wiki's "Lord El-Melloi II's Case Files (anime)" page). Canon runs twelve
 * cars: a three-car locomotive section, a dining car, a lobby car, five guest cars and two freight
 * cars ending in a rear deck, the second carriage being the Pandemonium Room where the auction is
 * held, "its inner walls crammed with glass cylinders containing more than ten thousand eyeballs".
 * All twelve stand here in the schema's order: the locomotive section (the locomotive, the
 * Pandemonium Room as the second carriage, then the main car Rircapello with the Mystic Eye
 * Projector), the dining car, the lobby car where the conductor Rodin keeps the trade, five
 * sleeper (guest) cars and two freight cars, the last ending in the rear deck. Guards (a gap-fill,
 * see {@link ZeppelinGuard}) keep Rircapello, a guest car and the first freight car. Gap-fill: that
 * Rircapello is the section's third car (canon only says it is one of the three).
 * <p>
 * Canon look used: the locomotive's face (a tall centre panel under one headlight, a Y-shaped
 * ridge, two blue strips hooking inward at the foot, shoulders stepping back either side) and the
 * lobby car (green striped wallpaper over dark wood wainscot, tall bookcases, cream armchairs round
 * a low table, a ceiling fan with a cluster of lamps, green carpet).
 * Gap-fills, no reference found: the carriages' sides and roofs (dark, like the locomotive, with
 * recessed windows and a stepped clerestory), the dining car, the sleeper compartments, the
 * Pandemonium Room's stage and seats (canon only gives its eye cylinders; its space-distorted
 * width does not fit a carriage here), the freight cars, and Rircapello's sides and chamber (canon,
 * the anime still: a dark armoured car under a ridge of fins striped in glowing red, the round red
 * lens Roseeye on its flank).
 * Local axes: x across (0..8: trim 0 and 8, walls 1 and 7, inside 2..6), y up (0 ballast, 1 rail,
 * 2 floor, 3..6 inside, 7..9 roof, 10..12 Rircapello's fins), z along (nose at low z).
 */
public class RailZeppelinPiece extends GroundedPiece {
    public static final int WIDTH = 9, HEIGHT = 13, LENGTH = 202;
    public static final ResourceKey<LootTable> FREIGHT = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "chests/rail_zeppelin"));
    private static final int LOCO = 3, LOCO_END = 22, CAR = 15;
    private enum Car { PANDEMONIUM, RIRCAPELLO, DINING, LOBBY, GUEST, GUEST2, GUEST3, GUEST4, GUEST5, FREIGHT, FREIGHT2 }
    /** First z of each carriage, one gangway block after the one before. */
    private static int start(Car c) { return LOCO_END + 2 + c.ordinal() * (CAR + 1); }
    private static final int[] SIDES = {0, 8};

    private boolean spawnedConductor;

    public RailZeppelinPiece(RandomSource random, int west, int north) {
        super(ModStructures.RAIL_ZEPPELIN_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public RailZeppelinPiece(CompoundTag tag) {
        super(ModStructures.RAIL_ZEPPELIN_PIECE.get(), tag);
        spawnedConductor = tag.getBooleanOr("Conductor", false);
    }

    /**
     * The train is canon and never changes; the line it stands on does, picked from the position:
     * the plan's gravel ballast and timber sleepers, a stone embankment with stone sleepers, or a
     * disused line gone to earth and moss. All three are gap-fills.
     */
    private static final java.util.List<java.util.Map<Block, Block>> LINES = java.util.List.of(java.util.Map.of(),
            java.util.Map.of(Blocks.GRAVEL, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.CRACKED_STONE_BRICKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.POLISHED_ANDESITE),
            java.util.Map.of(Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.ANDESITE, Blocks.MOSS_BLOCK, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_LOG));

    @Override
    protected BlockState swap(BlockState s, int x, int y, int z) {
        return y > 0 ? s : swap(s, LINES.get(variant(LINES.size())));   // only the bed, at and below the sleepers
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putBoolean("Conductor", spawnedConductor);
    }

    // ---- block helpers (local facings; placeBlock mirrors and rotates them) ----

    private void box(WorldGenLevel l, BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        generateBox(l, bb, x0, y0, z0, x1, y1, z1, s, s, false);
    }

    private static BlockState b(Block block) { return block.defaultBlockState(); }

    /** A stair whose tall back is toward {@code back}. */
    private static BlockState stair(Block block, Direction back) {
        return block.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    private static BlockState upsideDown(Block block, Direction back) {
        return stair(block, back).setValue(StairBlock.HALF, Half.TOP);
    }

    private static BlockState slab(Block block, SlabType type) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    /** Toward the middle of the train from side x. */
    private static Direction in(int x) { return x < 4 ? Direction.EAST : Direction.WEST; }

    /** The wall column next to trim column x (0 or 8). */
    private static int wall(int x) { return x < 4 ? 1 : 7; }

    /** A fixed one-in-n scatter, the same in every chunk that builds the block. */
    private static boolean worn(int x, int y, int z, int n) {
        return Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, n) == 0;
    }

    /** A chair whose sitter looks {@code toward}. */
    private void chair(WorldGenLevel l, BoundingBox bb, BlockState seat, int x, int y, int z, Direction toward) {
        placeBlock(l, seat.setValue(StairBlock.FACING, toward.getOpposite()), x, y, z, bb);
    }

    private void chair(WorldGenLevel l, BoundingBox bb, int x, int y, int z, Direction toward) {
        chair(l, bb, b(Blocks.DARK_OAK_STAIRS), x, y, z, toward);
    }

    /** A small table: a fence post under a white cloth. */
    private void table(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        placeBlock(l, b(Blocks.DARK_OAK_FENCE), x, y, z, bb);
        placeBlock(l, b(Blocks.CARPET.white()), x, y + 1, z, bb);
    }

    private void hangingLantern(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), x, y, z, bb);
    }

    /** The lobby's ceiling fan: four flat blades round a hanging lamp, just under the ceiling. */
    private void fan(WorldGenLevel l, BoundingBox bb, int z) {
        BlockState blade = b(Blocks.DARK_OAK_TRAPDOOR).setValue(TrapDoorBlock.HALF, Half.TOP);
        placeBlock(l, blade, 3, 6, z, bb);
        placeBlock(l, blade, 5, 6, z, bb);
        placeBlock(l, blade, 4, 6, z - 1, bb);
        placeBlock(l, blade, 4, 6, z + 1, bb);
        hangingLantern(l, bb, 4, 6, z);
    }

    private void door(WorldGenLevel l, BoundingBox bb, int x, int y, int z, Direction facing) {
        BlockState d = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, facing);
        placeBlock(l, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), x, y, z, bb);
        placeBlock(l, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), x, y + 1, z, bb);
    }

    /** A bed whose foot is at (x, y, z) and head one block {@code head}-ward. */
    private void bed(WorldGenLevel l, BoundingBox bb, int x, int y, int z, Direction head) {
        BlockState s = b(Blocks.BED.red()).setValue(HorizontalDirectionalBlock.FACING, head);
        placeBlock(l, s.setValue(BedBlock.PART, BedPart.FOOT), x, y, z, bb);
        placeBlock(l, s.setValue(BedBlock.PART, BedPart.HEAD), x + head.getStepX(), y, z + head.getStepZ(), bb);
    }

    /** A glow frame hung at (x, y, z) facing {@code facing}, holding an eyeball. */
    private void eyeFrame(WorldGenLevel l, BoundingBox bb, int x, int y, int z, Direction facing) {
        BlockPos pos = getWorldPos(x, y, z);
        if (!bb.isInside(pos)) return;
        GlowItemFrame frame = new GlowItemFrame(l.getLevel(), pos, getRotation().rotate(getMirror().mirror(facing)));
        frame.setItem(new ItemStack(Items.SPIDER_EYE), false);
        l.addFreshEntity(frame);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        // the cleared line, the ballast banked down to the ground, sleepers, one straight rail
        box(l, bb, 0, 1, 0, WIDTH - 1, HEIGHT - 1, LENGTH - 1, b(Blocks.AIR));
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++)
                fillColumnDown(l, b(worn(x, 0, z, 7) ? Blocks.ANDESITE : Blocks.GRAVEL), x, 0, z, bb);
        BlockState sleeper = b(Blocks.STRIPPED_SPRUCE_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int z = 0; z < LENGTH; z += 2) box(l, bb, 1, 0, z, 7, 0, z, sleeper);
        box(l, bb, 4, 1, 0, 4, 1, LENGTH - 1, b(Blocks.RAIL));

        locomotive(l, bb);
        pandemonium(l, bb);
        rircapello(l, bb);
        dining(l, bb);
        lobby(l, bb);
        for (Car c : new Car[]{Car.GUEST, Car.GUEST2, Car.GUEST3, Car.GUEST4, Car.GUEST5}) guest(l, bb, start(c));
        cargo(l, bb);
        freight(l, bb, random);
        gangway(l, bb, LOCO_END + 1);
        for (Car c : Car.values()) if (c != Car.FREIGHT2) gangway(l, bb, start(c) + CAR);
        guard(l, bb, 3, 3, start(Car.RIRCAPELLO) + 3);
        guard(l, bb, 5, 3, start(Car.RIRCAPELLO) + CAR - 3);
        guard(l, bb, 2, 3, start(Car.GUEST3) + 7);
        guard(l, bb, 4, 3, start(Car.FREIGHT) + 6);

        if (!spawnedConductor) {
            BlockPos pos = getWorldPos(4, 3, start(Car.LOBBY) + 7);
            if (bb.isInside(pos)) {
                spawnedConductor = true;
                EyeMerchant rodin = ModEntities.EYE_MERCHANT.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
                if (rodin != null) {
                    rodin.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
                    rodin.finalizeSpawn(l, l.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                    l.addFreshEntityWithPassengers(rodin);
                }
            }
        }
    }

    /** Wheels at x 2 and 6 and a frame either side of the rail, {@code z}..{@code z}+1. */
    private void bogie(WorldGenLevel l, BoundingBox bb, int z) {
        box(l, bb, 2, 1, z, 2, 1, z + 1, b(Blocks.POLISHED_BASALT));
        box(l, bb, 6, 1, z, 6, 1, z + 1, b(Blocks.POLISHED_BASALT));
        box(l, bb, 3, 1, z, 3, 1, z + 1, b(Blocks.POLISHED_BLACKSTONE));
        box(l, bb, 5, 1, z, 5, 1, z + 1, b(Blocks.POLISHED_BLACKSTONE));
    }

    /**
     * The stepped roof from z0 to z1 (gap-fill, after the clerestory coaches of the period): a thin
     * eave over the trim, sloping steps up to a raised middle, worn tiles here and there.
     */
    private void roof(WorldGenLevel l, BoundingBox bb, int z0, int z1, Block step, Block top) {
        for (int x : SIDES) {
            box(l, bb, x, 7, z0, x, 7, z1, slab(Blocks.POLISHED_DEEPSLATE_SLAB, SlabType.BOTTOM));
            box(l, bb, wall(x), 7, z0, wall(x), 7, z1, stair(step, in(x)));
            box(l, bb, x < 4 ? 2 : 6, 8, z0, x < 4 ? 2 : 6, 8, z1, stair(step, in(x)));
        }
        for (int z = z0; z <= z1; z++)
            for (int x = 3; x <= 5; x++)
                placeBlock(l, b(worn(x, 8, z, 11) ? Blocks.CRACKED_DEEPSLATE_TILES : top), x, 8, z, bb);
        box(l, bb, 3, 9, z0, 5, 9, z1, slab(Blocks.POLISHED_DEEPSLATE_SLAB, SlabType.BOTTOM));
    }

    /** The locomotive, its face at z = LOCO (canon face; the sides and roof behind it are a gap-fill). */
    private void locomotive(WorldGenLevel l, BoundingBox bb) {
        BlockState black = b(Blocks.POLISHED_BLACKSTONE);
        BlockState seam = b(Blocks.POLISHED_BLACKSTONE_BRICKS);
        BlockState ridge = b(Blocks.POLISHED_BASALT);
        BlockState blue = b(Blocks.SEA_LANTERN);
        for (int z : new int[]{LOCO + 2, LOCO + 9, LOCO + 15}) bogie(l, bb, z);
        // the body: the centre panel from the face back, the shoulders one block behind it,
        // the low side skirts two behind
        box(l, bb, 2, 2, LOCO, 6, 7, LOCO_END, black);
        box(l, bb, 1, 2, LOCO + 1, 7, 7, LOCO_END, black);
        for (int x : SIDES) {
            box(l, bb, x, 2, LOCO + 2, x, 3, LOCO_END, black);
            box(l, bb, x, 4, LOCO + 2, x, 4, LOCO_END, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, in(x)));
            box(l, bb, x, 1, LOCO + 2, x, 1, LOCO_END, upsideDown(Blocks.POLISHED_BLACKSTONE_STAIRS, in(x)));
            placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH), x, 2, LOCO + 1, bb);
            placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH), wall(x), 7, LOCO, bb);
            box(l, bb, wall(x), 2, LOCO, wall(x), 6, LOCO, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH));
            box(l, bb, wall(x), 6, LOCO + 6, wall(x), 6, LOCO_END - 2, b(Blocks.IRON_BARS));             // vents
            for (int z = LOCO + 5; z < LOCO_END; z += 4) box(l, bb, wall(x), 5, z, wall(x), 7, z, seam);   // plate seams
        }
        roof(l, bb, LOCO + 1, LOCO_END, Blocks.POLISHED_BLACKSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICKS);
        box(l, bb, 0, 7, LOCO + 1, 0, 7, LOCO + 1, b(Blocks.AIR));   // no eave over the stepped-back shoulder
        box(l, bb, 8, 7, LOCO + 1, 8, 7, LOCO + 1, b(Blocks.AIR));
        // the face: the Y-shaped ridge, the two blue strips hooking inward at the foot, the headlight
        box(l, bb, 2, 2, LOCO, 6, 8, LOCO, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, 4, 2, LOCO, 4, 6, LOCO, ridge);
        placeBlock(l, ridge, 3, 7, LOCO, bb);
        placeBlock(l, ridge, 5, 7, LOCO, bb);
        box(l, bb, 2, 4, LOCO, 2, 7, LOCO, blue);
        box(l, bb, 6, 4, LOCO, 6, 7, LOCO, blue);
        box(l, bb, 2, 3, LOCO, 3, 3, LOCO, blue);
        box(l, bb, 5, 3, LOCO, 6, 3, LOCO, blue);
        placeBlock(l, b(Blocks.PEARLESCENT_FROGLIGHT), 4, 8, LOCO, bb);
        placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.EAST), 2, 8, LOCO, bb);
        placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.WEST), 6, 8, LOCO, bb);
        placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.EAST), 3, 8, LOCO, bb);
        placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.WEST), 5, 8, LOCO, bb);
        box(l, bb, 3, 9, LOCO, 5, 9, LOCO, slab(Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.BOTTOM));   // the lamp's hood
        box(l, bb, 2, 1, LOCO, 6, 1, LOCO, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH)); // skirt
        // the cab behind the face, with side windows; vents along the engine; a corridor to the back door
        box(l, bb, 2, 3, LOCO + 1, 6, 6, LOCO + 4, b(Blocks.AIR));
        box(l, bb, 2, 2, LOCO + 1, 6, 2, LOCO + 4, b(Blocks.DARK_OAK_PLANKS));
        for (int x : SIDES) box(l, bb, wall(x), 5, LOCO + 2, wall(x), 6, LOCO + 4, b(Blocks.TINTED_GLASS));
        box(l, bb, 2, 3, LOCO + 1, 6, 3, LOCO + 1, b(Blocks.POLISHED_BLACKSTONE_SLAB)); // the driver's desk
        chair(l, bb, 4, 3, LOCO + 3, Direction.NORTH);
        hangingLantern(l, bb, 4, 6, LOCO + 2);
        box(l, bb, 2, 3, LOCO + 5, 2, 4, LOCO_END - 1, b(Blocks.AIR));
        box(l, bb, 2, 3, LOCO_END - 1, 4, 4, LOCO_END - 1, b(Blocks.AIR));
        box(l, bb, 4, 3, LOCO_END, 4, 4, LOCO_END, b(Blocks.AIR));
    }

    /**
     * A carriage from {@code z0}: floor and belt line, skirt, walls of tile behind a pilastered
     * trim course and cornice, the stepped roof, doors, and inside (when {@code fancy}) dark oak
     * wainscot and cornice round green wallpaper, as in the anime's lobby car; plain spruce otherwise.
     */
    private void shell(WorldGenLevel l, BoundingBox bb, int z0, boolean fancy) {
        int z1 = z0 + CAR - 1;
        BlockState tile = b(Blocks.DEEPSLATE_TILES);
        BlockState panel = b(fancy ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS);
        BlockState paper = fancy ? b(Blocks.DYED_TERRACOTTA.green()) : panel;
        bogie(l, bb, z0 + 2);
        bogie(l, bb, z1 - 3);
        box(l, bb, 1, 2, z0, 7, 2, z1, b(Blocks.POLISHED_DEEPSLATE));
        box(l, bb, 2, 2, z0 + 1, 6, 2, z1 - 1, panel);
        box(l, bb, 1, 3, z0, 7, 6, z1, tile);
        box(l, bb, 2, 3, z0 + 1, 6, 6, z1 - 1, b(Blocks.AIR));
        for (int x : SIDES) {
            box(l, bb, x, 2, z0, x, 2, z1, slab(Blocks.POLISHED_DEEPSLATE_SLAB, SlabType.TOP));       // belt line
            box(l, bb, wall(x), 1, z0 + 5, wall(x), 1, z1 - 5, upsideDown(Blocks.POLISHED_DEEPSLATE_STAIRS, in(x))); // skirt
            box(l, bb, x, 3, z0, x, 3, z1, tile);                                                     // lower panel
            box(l, bb, x, 4, z0, x, 5, z1, b(Blocks.POLISHED_DEEPSLATE));                             // pilasters
            for (int z = z0; z <= z1; z++)
                if (worn(x, 3, z, 9)) placeBlock(l, b(Blocks.CRACKED_DEEPSLATE_TILES), x, 3, z, bb);
            box(l, bb, x, 6, z0, x, 6, z1, upsideDown(Blocks.POLISHED_DEEPSLATE_STAIRS, in(x)));       // cornice
            int w = wall(x);
            box(l, bb, w, 3, z0 + 1, w, 3, z1 - 1, panel);
            box(l, bb, w, 4, z0 + 1, w, 5, z1 - 1, paper);
            box(l, bb, w, 6, z0 + 1, w, 6, z1 - 1, panel);
            if (fancy) box(l, bb, x < 4 ? 2 : 6, 6, z0 + 1, x < 4 ? 2 : 6, 6, z1 - 1,
                    upsideDown(Blocks.DARK_OAK_STAIRS, in(x).getOpposite()));
        }
        for (int z : new int[]{z0, z1}) {
            box(l, bb, 2, 3, z, 6, 3, z, panel);
            box(l, bb, 2, 4, z, 6, 5, z, paper);
            box(l, bb, 2, 6, z, 6, 6, z, panel);
            box(l, bb, 4, 3, z, 4, 4, z, b(Blocks.AIR));
        }
        box(l, bb, 2, 7, z0 + 1, 6, 7, z1 - 1, panel);   // the ceiling, under the roof's middle
        roof(l, bb, z0, z1, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES);
        // the side doors, a step up from the trackside, a lamp over each under a solid lintel
        for (int x : SIDES) {
            door(l, bb, wall(x), 3, z0 + 1, in(x));
            box(l, bb, x, 3, z0 + 1, x, 5, z0 + 1, b(Blocks.AIR));
            placeBlock(l, stair(Blocks.POLISHED_DEEPSLATE_STAIRS, in(x)), x, 2, z0 + 1, bb);
            placeBlock(l, b(Blocks.POLISHED_DEEPSLATE), x, 6, z0 + 1, bb);
            hangingLantern(l, bb, x, 5, z0 + 1);
        }
    }

    /** Pairs of windows along side {@code x} (0 or 8), from z0 to z1: recessed panes between pilasters, a sill under each. */
    private void windows(WorldGenLevel l, BoundingBox bb, int x, int z0, int z1) {
        BlockState pane = b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
        for (int z = z0; z <= z1; z++)
            if ((z - z0) % 3 != 2) {
                box(l, bb, x, 4, z, x, 5, z, b(Blocks.AIR));
                box(l, bb, wall(x), 4, z, wall(x), 5, z, pane);
                placeBlock(l, stair(Blocks.POLISHED_DEEPSLATE_STAIRS, in(x)), x, 3, z, bb);
            }
    }

    /** The covered walk between two cars at {@code z}: black bellows round a one-block passage. */
    private void gangway(WorldGenLevel l, BoundingBox bb, int z) {
        box(l, bb, 2, 2, z, 6, 2, z, b(Blocks.POLISHED_DEEPSLATE));
        box(l, bb, 2, 3, z, 6, 7, z, b(Blocks.WOOL.black()));
        box(l, bb, 4, 3, z, 4, 4, z, b(Blocks.AIR));
    }

    /**
     * The Pandemonium Room: no windows, its walls glass cylinders full of eyes floor to ceiling
     * (canon), seats facing Leandra's lectern on a curtained stage (gap-fill).
     */
    private void pandemonium(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.PANDEMONIUM), z1 = z0 + CAR - 1;
        shell(l, bb, z0, true);
        for (int z = z0 + 2; z <= z1 - 1; z++) {
            boolean pillar = (z - z0) % 4 == 2;
            for (int x : new int[]{2, 6}) {
                if (pillar) {
                    box(l, bb, x, 3, z, x, 6, z, b(Blocks.STRIPPED_DARK_OAK_LOG));
                    continue;
                }
                placeBlock(l, b(Blocks.CHISELED_DEEPSLATE), x, 3, z, bb);
                box(l, bb, x, 4, z, x, 6, z, b(Blocks.GLASS));
                Direction in = x == 2 ? Direction.EAST : Direction.WEST;
                eyeFrame(l, bb, x + in.getStepX(), 4, z, in);
                eyeFrame(l, bb, x + in.getStepX(), 5, z, in);
            }
        }
        box(l, bb, 3, 3, z0 + 1, 5, 3, z1 - 4, b(Blocks.CARPET.red()));
        for (int z = z0 + 3; z <= z1 - 5; z += 2) {
            chair(l, bb, 3, 3, z, Direction.SOUTH);
            chair(l, bb, 5, 3, z, Direction.SOUTH);
        }
        // the stage: a dark oak dais before a red curtain, the lectern on it
        box(l, bb, 3, 3, z1 - 3, 5, 3, z1 - 1, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
        box(l, bb, 3, 4, z1, 5, 6, z1, b(Blocks.WOOL.red()));
        placeBlock(l, b(Blocks.WOOL.red()), 3, 3, z1, bb);
        placeBlock(l, b(Blocks.WOOL.red()), 5, 3, z1, bb);
        box(l, bb, 4, 3, z1, 4, 4, z1, b(Blocks.AIR));   // the way on, through the curtain
        placeBlock(l, b(Blocks.LECTERN).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 4, 3, z1 - 2, bb);
        for (int z = z0 + 3; z < z1; z += 4) hangingLantern(l, bb, 4, 6, z);
    }

    /** The dining car (gap-fill): booths of two either side of the aisle, the galley behind a partition. */
    private void dining(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.DINING), z1 = z0 + CAR - 1, galley = z1 - 4;
        shell(l, bb, z0, true);
        for (int x : SIDES) windows(l, bb, x, z0 + 2, galley - 1);
        box(l, bb, 4, 3, z0 + 1, 4, 3, galley, b(Blocks.CARPET.red()));
        for (int z = z0 + 2; z <= galley - 3; z += 3)
            for (int x : new int[]{2, 3, 5, 6}) {
                chair(l, bb, x, 3, z, Direction.SOUTH);
                table(l, bb, x, 3, z + 1);
                chair(l, bb, x, 3, z + 2, Direction.NORTH);
                if (x == 3 || x == 5) hangingLantern(l, bb, x, 6, z + 1);
            }
        // the galley partition with its doorway, then the counter, smokers and barrels
        box(l, bb, 2, 3, galley, 6, 6, galley, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, 4, 3, galley, 4, 4, galley, b(Blocks.AIR));
        for (int x : new int[]{2, 3, 5, 6}) {
            placeBlock(l, slab(Blocks.DARK_OAK_SLAB, SlabType.TOP), x, 3, galley + 1, bb);
            placeBlock(l, x == 2 || x == 6 ? b(Blocks.SMOKER) : b(Blocks.BARREL), x, 3, z1 - 1, bb);
        }
        placeBlock(l, b(Blocks.POTTED_RED_TULIP), 3, 4, galley + 1, bb);
        placeBlock(l, b(Blocks.CAULDRON), 2, 3, galley + 2, bb);
        hangingLantern(l, bb, 4, 6, galley + 2);
    }

    /**
     * The lobby car (canon, the anime still): green carpet, bookcases at both ends, cream armchairs
     * round low tables under ceiling fans. Rodin stands in the aisle between them.
     */
    private void lobby(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.LOBBY), z1 = z0 + CAR - 1;
        BlockState armchair = b(Blocks.SMOOTH_SANDSTONE_STAIRS);
        shell(l, bb, z0, true);
        for (int x : SIDES) windows(l, bb, x, z0 + 3, z1 - 3);
        box(l, bb, 2, 3, z0 + 1, 6, 3, z1 - 1, b(Blocks.CARPET.green()));
        box(l, bb, 3, 3, z0 + 1, 3, 5, z0 + 1, b(Blocks.BOOKSHELF));   // narrower at the front: the side doors open here
        box(l, bb, 5, 3, z0 + 1, 5, 5, z0 + 1, b(Blocks.BOOKSHELF));
        box(l, bb, 2, 3, z1 - 1, 3, 5, z1 - 1, b(Blocks.BOOKSHELF));
        box(l, bb, 5, 3, z1 - 1, 6, 5, z1 - 1, b(Blocks.BOOKSHELF));
        for (int c : new int[]{z0 + 4, z1 - 4}) {
            for (int x : new int[]{3, 5}) {
                int outer = x == 3 ? 2 : 6;
                chair(l, bb, armchair, x, 3, c - 1, Direction.SOUTH);
                placeBlock(l, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM), x, 3, c, bb);   // the low table
                chair(l, bb, armchair, x, 3, c + 1, Direction.NORTH);
                chair(l, bb, armchair, outer, 3, c, x == 3 ? Direction.EAST : Direction.WEST);
            }
            fan(l, bb, c);
        }
        placeBlock(l, b(Blocks.POTTED_FERN), 2, 3, z0 + 7, bb);
        placeBlock(l, b(Blocks.POTTED_AZALEA), 6, 3, z0 + 7, bb);
        hangingLantern(l, bb, 4, 6, z0 + 7);
    }

    /**
     * The main car Rircapello (canon look from the anime still, its layout a gap-fill): armoured in
     * blackstone, a red stripe along each flank, a ridge of swept fins along the roof, and the round
     * red lens Roseeye on each flank. Inside, no windows: a dark chamber lit red through the lenses,
     * the Mystic Eye Projector on a dais in the middle, aimed at the lens.
     */
    private void rircapello(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.RIRCAPELLO), z1 = z0 + CAR - 1, mid = z0 + CAR / 2;
        shell(l, bb, z0, false);
        BlockState armour = b(Blocks.POLISHED_BLACKSTONE), stripe = b(Blocks.CONCRETE.red());
        for (int x : SIDES) {
            box(l, bb, x, 3, z0 + 2, x, 5, z1 - 1, armour);                 // armour over the pilasters
            box(l, bb, x, 5, z0 + 2, x, 5, z1 - 1, stripe);
            int w = wall(x);
            box(l, bb, w, 3, z0 + 2, w, 6, z1 - 1, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
            // Roseeye: a red lens five across, ringed in black, through the flank
            for (int dz = -2; dz <= 2; dz++)
                for (int y = 2; y <= 6; y++) {
                    int ring = Math.max(Math.abs(dz), Math.abs(y - 4));
                    if (ring == 2 && Math.abs(dz) == 2 && Math.abs(y - 4) == 2) continue;   // round the corners
                    BlockState lens = ring == 2 ? b(Blocks.POLISHED_BASALT) : b(Blocks.STAINED_GLASS.red());
                    placeBlock(l, lens, x, y, mid + dz, bb);
                    if (ring < 2) placeBlock(l, lens, w, y, mid + dz, bb);
                }
        }
        // the fins: swept back along the ridge, every other one taller, red where they meet the roof
        for (int z = z0 + 1; z <= z1 - 1; z += 2) {
            placeBlock(l, stripe, 4, 9, z, bb);
            placeBlock(l, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH), 4, 10, z, bb);
            if ((z - z0) % 4 == 1) placeBlock(l, b(Blocks.POLISHED_BLACKSTONE_WALL), 4, 11, z, bb);
        }
        // the chamber: black floor, the Projector on its dais facing the lens on the x = 0 side
        box(l, bb, 2, 2, z0 + 2, 6, 2, z1 - 1, b(Blocks.POLISHED_BLACKSTONE_BRICKS));
        box(l, bb, 3, 2, mid - 1, 5, 2, mid + 1, b(Blocks.CHISELED_POLISHED_BLACKSTONE));
        placeBlock(l, ModBlocks.MYSTIC_EYE_PROJECTOR.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST), 4, 3, mid, bb);
        for (int z : new int[]{mid - 4, mid + 4}) placeBlock(l, b(Blocks.LIGHT).setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 11), 4, 6, z, bb);
    }

    /** The first freight car (gap-fill): crates and barrels stacked either side of the aisle, a guard among them. */
    private void cargo(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.FREIGHT), z1 = z0 + CAR - 1;
        shell(l, bb, z0, false);
        for (int z = z0 + 3; z <= z1 - 2; z++) {
            box(l, bb, 2, 3, z, 2, worn(2, 3, z, 2) ? 5 : 4, z, b(worn(2, 4, z, 3) ? Blocks.BARREL : Blocks.SPRUCE_PLANKS));
            box(l, bb, 6, 3, z, 6, worn(6, 3, z, 2) ? 5 : 4, z, b(worn(6, 4, z, 3) ? Blocks.BARREL : Blocks.SPRUCE_PLANKS));
        }
        hangingLantern(l, bb, 4, 6, z0 + 7);
    }

    /** A guard at its post (local x, y, z), placed by the chunk that holds it. */
    private void guard(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        BlockPos pos = getWorldPos(x, y, z);
        if (!bb.isInside(pos)) return;
        ZeppelinGuard g = ModEntities.ZEPPELIN_GUARD.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (g == null) return;
        g.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
        g.setHomeTo(pos, ZeppelinGuard.HOME);
        g.finalizeSpawn(l, l.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        l.addFreshEntityWithPassengers(g);
    }

    /** A sleeper (guest) car (gap-fill): a carpeted corridor down the x = 2 side, three panelled compartments off it. */
    private void guest(WorldGenLevel l, BoundingBox bb, int z0) {
        int z1 = z0 + CAR - 1;
        shell(l, bb, z0, true);
        windows(l, bb, 0, z0 + 2, z1 - 1);
        box(l, bb, 2, 3, z0 + 1, 2, 3, z1 - 1, b(Blocks.CARPET.red()));
        BlockState pane = b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
        for (int c = 0; c < 3; c++) {
            int a = z0 + 3 + 3 * c;                                // the compartment is a, a + 1
            box(l, bb, 3, 3, a - 1, 6, 6, a - 1, b(Blocks.DARK_OAK_PLANKS));
            box(l, bb, 3, 3, a, 3, 6, a + 1, b(Blocks.DARK_OAK_PLANKS));
            door(l, bb, 3, 3, a + 1, Direction.WEST);
            bed(l, bb, 6, 3, a + 1, Direction.NORTH);
            table(l, bb, 4, 3, a);
            chair(l, bb, 5, 3, a, Direction.WEST);
            box(l, bb, 4, 3, a + 1, 5, 3, a + 1, b(Blocks.CARPET.red()));
            hangingLantern(l, bb, 4, 6, a);
            box(l, bb, 8, 4, a, 8, 5, a + 1, b(Blocks.AIR));   // the compartment's own window
            box(l, bb, 7, 4, a, 7, 5, a + 1, pane);
            box(l, bb, 8, 3, a, 8, 3, a + 1, stair(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.WEST));
        }
        box(l, bb, 3, 3, z0 + 11, 6, 6, z0 + 11, b(Blocks.DARK_OAK_PLANKS));
        hangingLantern(l, bb, 2, 6, z0 + 4);
        hangingLantern(l, bb, 2, 6, z0 + 10);
    }

    /** The last freight car (gap-fill): a sliding side door, barrels and the cargo chest, then the rear deck. */
    private void freight(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        int z0 = start(Car.FREIGHT2), z1 = z0 + CAR - 1, back = z1 - 2;
        shell(l, bb, z0, false);
        box(l, bb, 0, 3, z0 + 5, 1, 5, z0 + 7, b(Blocks.AIR));     // the sliding door, open
        box(l, bb, 8, 3, z0 + 5, 8, 5, z0 + 7, b(Blocks.DARK_OAK_PLANKS));   // and the far one, shut
        for (int z = z0 + 2; z <= back - 1; z++) {
            if (z >= z0 + 5 && z <= z0 + 7) continue;
            box(l, bb, 6, 3, z, 6, 4, z, b(Blocks.BARREL));
            if (z < z0 + 4) box(l, bb, 2, 3, z, 2, 3, z, b(Blocks.BARREL));
        }
        createChest(l, bb, random, 2, 3, back - 1, FREIGHT);
        hangingLantern(l, bb, 4, 6, z0 + 6);
        // the rear deck: open above the floor, railed, under the roof's end
        box(l, bb, 1, 3, back, 7, 6, back, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, 4, 3, back, 4, 4, back, b(Blocks.AIR));
        box(l, bb, 0, 3, back + 1, 8, 5, z1, b(Blocks.AIR));
        box(l, bb, 1, 6, back + 1, 7, 6, z1, b(Blocks.AIR));
        box(l, bb, 1, 3, z1, 7, 3, z1, b(Blocks.DARK_OAK_FENCE));
        box(l, bb, 1, 3, back + 1, 1, 3, z1, b(Blocks.DARK_OAK_FENCE));
        box(l, bb, 7, 3, back + 1, 7, 3, z1, b(Blocks.DARK_OAK_FENCE));
        hangingLantern(l, bb, 4, 6, z1);
    }
}
