package com.fatemagecraft.church;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import com.fatemagecraft.util.GroundedPiece;

/**
 * A chapel of the Holy Church, after the Fuyuki Church (TYPE-MOON wiki, "Fuyuki Church", its
 * gallery: "Fuyuki church.png", "Fuyuki church hall.png"). Canon look used: a white Gothic-revival
 * church with grey trim on its buttress pilasters, string course and pointed windows; a taller nave
 * between lean-to aisles under dark roofs; three pointed doorways with a statue of the Virgin before
 * the middle one on a pale forecourt; a slender tower rising from the front gable to a green-grey
 * spire and a cross. Inside: a white vaulted ceiling over wooden columns and beams that set off the
 * aisles, dark pews, a red-carpeted chancel up a step before a wood-panelled wall and a tall pointed
 * window, white-clothed side tables and a pulpit.
 * A {@link Priest} keeps the altar and an {@link Executor} is stationed inside the door.
 * Behind it, the courtyard ("Fuyuki church courtyard.png"): a cloister of round arches on square
 * grey piers under a cream upper storey of windows, round a paved garth with a fountain in the
 * middle, potted plants, and vines up the piers; lanterns hang in the walks.
 * Gap-fills: the proportions and block choices, the statue (a block stand-in), the bell, the
 * chest behind the altar, and where the courtyard stands (behind the chancel, doors from both
 * aisles) and its size. The rooms of the upper storey stay closed: the residence (Kotomine's
 * study, Caren's room) is left out with the Grail War.
 * Local axes: x across (aisles 1..2 and 12..13, arcades 3 and 11, nave 4..10), z from the
 * forecourt (0..1) through the facade (2) to the back wall (23), then the courtyard (24..36).
 */
public class ChurchPiece extends GroundedPiece {
    public static final int WIDTH = 15, HEIGHT = 27, LENGTH = 37;
    private static final int FRONT = 2, NAVE = FRONT + 1, BACK = 23, MID = WIDTH / 2, CHANCEL = 19;
    /** The courtyard behind the church: its south wall, and its arcade on that side. */
    private static final int SOUTH = LENGTH - 1, ARCADE = SOUTH - 3;
    /** The z of each column and side pilaster between the window bays. */
    private static final int[] BAYS = {6, 10, 14, 18};
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> VESTRY =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(com.fatemagecraft.FateMagecraft.MOD_ID, "chests/church_vestry"));

    public ChurchPiece(RandomSource random, int west, int north) {
        super(ModStructures.CHURCH_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public ChurchPiece(CompoundTag tag) {
        super(ModStructures.CHURCH_PIECE.get(), tag);
    }

    /**
     * Three churches, picked from the position: the plan's white Fuyuki Church, a weathered grey
     * stone church gone to moss, and a warm sandstone one (the Church stands the world over). The
     * two others are gap-fills.
     */
    private static final java.util.List<java.util.Map<Block, Block>> STONES = java.util.List.of(java.util.Map.of(),
            java.util.Map.of(Blocks.CALCITE, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_STAIRS,
                    Blocks.POLISHED_DIORITE, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.DIORITE_WALL, Blocks.ANDESITE_WALL),
            java.util.Map.of(Blocks.CALCITE, Blocks.SMOOTH_SANDSTONE, Blocks.STONE_BRICKS, Blocks.CUT_SANDSTONE, Blocks.STONE_BRICK_STAIRS, Blocks.SANDSTONE_STAIRS,
                    Blocks.CHISELED_STONE_BRICKS, Blocks.CHISELED_SANDSTONE, Blocks.CRACKED_STONE_BRICKS, Blocks.SANDSTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.SANDSTONE,
                    Blocks.POLISHED_DIORITE, Blocks.SMOOTH_SANDSTONE, Blocks.POLISHED_DIORITE_STAIRS, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.DIORITE_WALL, Blocks.SANDSTONE_WALL));

    @Override
    protected BlockState swap(BlockState s, int x, int y, int z) {
        return swap(s, STONES.get(variant(STONES.size())));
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

    private static BlockState pane(boolean alongZ) {
        BlockState p = Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
        return alongZ ? p.setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true)
                : p.setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
    }

    /** A fixed one-in-n scatter, the same in every chunk that builds the block. */
    private static boolean worn(int x, int y, int z, int n) {
        return Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, n) == 0;
    }

    private void hangingLantern(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), x, y, z, bb);
    }

    /**
     * A pointed window three wide in a side wall (x 0 or 14) centred on z, panes from y0 to y1,
     * its point one higher between two upside-down grey stairs.
     */
    private void sideWindow(WorldGenLevel l, BoundingBox bb, int x, int z, int y0, int y1) {
        box(l, bb, x, y0, z - 1, x, y1, z + 1, pane(true));
        placeBlock(l, pane(true), x, y1 + 1, z, bb);
        placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.NORTH), x, y1 + 1, z - 1, bb);
        placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH), x, y1 + 1, z + 1, bb);
    }

    /** The same in an end wall (z FRONT or BACK), centred on x. */
    private void endWindow(WorldGenLevel l, BoundingBox bb, int x, int z, int y0, int y1) {
        box(l, bb, x - 1, y0, z, x + 1, y1, z, pane(false));
        placeBlock(l, pane(false), x, y1 + 1, z, bb);
        placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.WEST), x - 1, y1 + 1, z, bb);
        placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.EAST), x + 1, y1 + 1, z, bb);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        if (!updateAverageGroundHeight(l, bb, 0)) return;
        BlockState wall = b(Blocks.CALCITE), trim = b(Blocks.STONE_BRICKS), air = b(Blocks.AIR);
        Block roof = Blocks.DEEPSLATE_TILE_STAIRS;

        // Footing, the pale forecourt, the wooden floor inside, and air above.
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                fillColumnDown(l, trim, x, -1, z, bb);
                boolean inside = x > 0 && x < WIDTH - 1 && z > FRONT && z < BACK;
                placeBlock(l, b(z < FRONT ? Blocks.SMOOTH_STONE : inside ? Blocks.SPRUCE_PLANKS : Blocks.STONE_BRICKS), x, 0, z, bb);
                for (int y = 1; y < HEIGHT; y++) placeBlock(l, air, x, y, z, bb);
            }

        // The aisles' outer walls and the end walls, on a stone base course, under a grey band.
        for (int x : new int[]{0, WIDTH - 1}) box(l, bb, x, 1, FRONT, x, 6, BACK, wall);
        for (int z : new int[]{FRONT, BACK}) box(l, bb, 0, 1, z, WIDTH - 1, 6, z, wall);
        for (int x = 0; x < WIDTH; x++)
            for (int z = FRONT; z <= BACK; z++) {
                if (x > 0 && x < WIDTH - 1 && z > FRONT && z < BACK) continue;
                placeBlock(l, b(worn(x, 1, z, 7) ? Blocks.MOSSY_STONE_BRICKS : worn(x, 1, z, 5) ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS), x, 1, z, bb);
                placeBlock(l, b(Blocks.POLISHED_ANDESITE), x, 6, z, bb);
            }
        for (int z : BAYS) for (int x : new int[]{0, WIDTH - 1}) box(l, bb, x, 2, z, x, 5, z, trim);   // side pilasters

        // The arcades: wooden columns under a beam, the clerestory wall above, and the gables.
        BlockState beam = b(Blocks.STRIPPED_DARK_OAK_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int x : new int[]{3, WIDTH - 4}) {
            for (int z : BAYS) {
                box(l, bb, x, 1, z, x, 5, z, b(Blocks.STRIPPED_DARK_OAK_LOG));
                placeBlock(l, b(Blocks.DARK_OAK_PLANKS), x, 6, z, bb);
            }
            box(l, bb, x, 7, NAVE, x, 7, BACK - 1, beam);
            box(l, bb, x, 8, FRONT, x, 10, BACK, wall);
            for (int z : new int[]{FRONT, BACK}) box(l, bb, x, 7, z, x, 7, z, wall);
        }
        for (int z : new int[]{FRONT, BACK}) box(l, bb, 3, 7, z, WIDTH - 4, 10, z, wall);   // the end walls up to the gables
        // the lean-to aisle roofs, their end gables filled in
        for (int s = 0; s < 2; s++) {
            Direction in = s == 0 ? Direction.EAST : Direction.WEST;
            for (int i = 0; i < 3; i++) {
                int x = s == 0 ? i : WIDTH - 1 - i;
                box(l, bb, x, 7 + i, FRONT, x, 7 + i, BACK, stair(roof, in));
                for (int z : new int[]{FRONT, BACK}) if (i > 0) box(l, bb, x, 7, z, x, 6 + i, z, wall);
            }
        }
        // the nave roof, its gables, and the white stepped vault beneath it
        for (int i = 0; i < 4; i++) {
            for (int s = 0; s < 2; s++) {
                int x = s == 0 ? 3 + i : WIDTH - 4 - i;
                Direction in = s == 0 ? Direction.EAST : Direction.WEST;
                box(l, bb, x, 11 + i, FRONT, x, 11 + i, BACK, stair(roof, in));
                if (i > 0) box(l, bb, x, 10 + i, NAVE, x, 10 + i, BACK - 1, upsideDown(Blocks.POLISHED_DIORITE_STAIRS, in.getOpposite()));
            }
            for (int z : new int[]{FRONT, BACK}) box(l, bb, 4 + i, 11 + i, z, WIDTH - 5 - i, 11 + i, z, wall);
        }
        box(l, bb, MID, 15, FRONT, MID, 15, BACK, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, MID, 14, NAVE, MID, 14, BACK - 1, b(Blocks.POLISHED_DIORITE));
        box(l, bb, 4, 10, NAVE, WIDTH - 5, 10, BACK - 1, air);

        facade(l, bb);
        tower(l, bb);

        // Windows down both aisles, one to a bay.
        int[] bayStarts = {FRONT, BAYS[0], BAYS[1], BAYS[2], BAYS[3], BACK};
        for (int i = 0; i + 1 < bayStarts.length; i++) {
            int c = (bayStarts[i] + bayStarts[i + 1]) / 2;
            sideWindow(l, bb, 0, c, 2, 4);
            sideWindow(l, bb, WIDTH - 1, c, 2, 4);
        }
        // the tall chancel window, its tracery the panes' own frames
        endWindow(l, bb, MID, BACK, 5, 9);

        nave(l, bb);
        courtyard(l, bb);
        // the vestry chest behind the altar: spare Keys, candles, and sometimes a Sacrament's scripture
        createChest(l, bb, random, MID, 2, BACK - 2, VESTRY);

        station(l, bb, ModEntities.PRIEST.get(), MID, CHANCEL - 2);
        station(l, bb, ModEntities.EXECUTOR.get(), MID - 1, NAVE);
    }

    /** The west front: buttresses, three pointed doorways, the great window, a string course, the statue. */
    private void facade(WorldGenLevel l, BoundingBox bb) {
        for (int x : new int[]{0, 3, WIDTH - 4, WIDTH - 1}) {
            box(l, bb, x, 1, FRONT - 1, x, 6, FRONT - 1, b(Blocks.STONE_BRICKS));
            placeBlock(l, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH), x, 7, FRONT - 1, bb);
        }
        box(l, bb, 4, 5, FRONT, WIDTH - 5, 5, FRONT, b(Blocks.STONE_BRICKS));   // string course
        // the middle doorway, open, under a pointed head
        box(l, bb, MID - 1, 1, FRONT, MID + 1, 3, FRONT, b(Blocks.AIR));
        placeBlock(l, b(Blocks.AIR), MID, 4, FRONT, bb);
        placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.WEST), MID - 1, 4, FRONT, bb);
        placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.EAST), MID + 1, 4, FRONT, bb);
        // the aisle doors
        for (int x : new int[]{1, WIDTH - 2}) {
            BlockState d = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, Direction.NORTH);
            placeBlock(l, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), x, 1, FRONT, bb);
            placeBlock(l, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), x, 2, FRONT, bb);
            placeBlock(l, b(Blocks.STONE_BRICKS), x, 3, FRONT, bb);
        }
        endWindow(l, bb, MID, FRONT, 6, 8);
        // the statue of the Virgin on her pedestal before the middle door (a block stand-in)
        placeBlock(l, b(Blocks.CHISELED_STONE_BRICKS), MID, 1, 0, bb);
        placeBlock(l, b(Blocks.POLISHED_DIORITE), MID, 2, 0, bb);
        placeBlock(l, b(Blocks.DIORITE_WALL), MID, 3, 0, bb);
    }

    /** The tower over the front gable: a belfry with its bell, then the green copper spire and the cross. */
    private void tower(WorldGenLevel l, BoundingBox bb) {
        int z0 = FRONT, z1 = FRONT + 2, zc = FRONT + 1;
        box(l, bb, MID - 1, 11, z0, MID + 1, 18, z1, b(Blocks.CALCITE));
        for (int x : new int[]{MID - 1, MID + 1})
            for (int z : new int[]{z0, z1}) box(l, bb, x, 11, z, x, 18, z, b(Blocks.STONE_BRICKS));   // corner pilasters
        placeBlock(l, b(Blocks.CHISELED_STONE_BRICKS), MID, 13, z0, bb);                              // the round window
        // the belfry: an opening in each face, the bell hung inside
        box(l, bb, MID, 15, z0, MID, 16, z1, b(Blocks.AIR));
        box(l, bb, MID - 1, 15, zc, MID + 1, 16, zc, b(Blocks.AIR));
        placeBlock(l, b(Blocks.BELL).setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), MID, 16, zc, bb);
        // the spire
        Block copper = Blocks.CUT_COPPER.waxed().oxidized(), copperStairs = Blocks.CUT_COPPER_STAIRS.waxed().oxidized();
        for (int x = MID - 1; x <= MID + 1; x++)
            for (int z = z0; z <= z1; z++) {
                Direction back = x < MID ? Direction.EAST : x > MID ? Direction.WEST : z < zc ? Direction.SOUTH : Direction.NORTH;
                placeBlock(l, x == MID && z == zc ? b(copper) : stair(copperStairs, back), x, 19, z, bb);
            }
        box(l, bb, MID, 20, zc, MID, 21, zc, b(copper));
        BlockState iron = b(Blocks.IRON_BLOCK);
        box(l, bb, MID, 22, zc, MID, 25, zc, iron);
        placeBlock(l, iron, MID - 1, 24, zc, bb);
        placeBlock(l, iron, MID + 1, 24, zc, bb);
    }

    /** Inside: the aisle down the middle, pews either side, lamps, and the raised chancel. */
    private void nave(WorldGenLevel l, BoundingBox bb) {
        BlockState red = b(Blocks.CARPET.pick(DyeColor.RED));
        BlockState pew = stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH);
        for (int z = NAVE; z < CHANCEL - 1; z++) placeBlock(l, red, MID, 1, z, bb);
        for (int z = NAVE + 2; z <= CHANCEL - 4; z += 2)
            for (int x = 4; x <= WIDTH - 5; x++)
                if (x != MID) placeBlock(l, pew, x, 1, z, bb);
        // lamps: on chains down the nave, and under the arcade beams
        for (int z : new int[]{8, 14}) {
            box(l, bb, MID, 11, z, MID, 13, z, b(Blocks.IRON_CHAIN));
            hangingLantern(l, bb, MID, 10, z);
        }
        for (int x : new int[]{3, WIDTH - 4}) for (int z : new int[]{8, 12, 16}) hangingLantern(l, bb, x, 6, z);
        // the chancel: one step up, carpeted, the panelled wall, the altar with its lights, the side tables, the pulpit
        box(l, bb, 4, 1, CHANCEL, WIDTH - 5, 1, BACK - 1, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, 4, 1, CHANCEL - 1, WIDTH - 5, 1, CHANCEL - 1, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
        box(l, bb, 5, 2, CHANCEL, WIDTH - 6, 2, BACK - 2, red);
        box(l, bb, 4, 2, BACK - 1, WIDTH - 5, 4, BACK - 1, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, MID - 1, 2, CHANCEL + 1, MID + 1, 2, CHANCEL + 1, b(Blocks.SMOOTH_QUARTZ));
        placeBlock(l, b(Blocks.LANTERN), MID - 1, 3, CHANCEL + 1, bb);
        placeBlock(l, b(Blocks.LANTERN), MID + 1, 3, CHANCEL + 1, bb);
        for (int x : new int[]{5, WIDTH - 6}) {
            placeBlock(l, b(Blocks.DARK_OAK_FENCE), x, 2, BACK - 2, bb);
            placeBlock(l, b(Blocks.CARPET.pick(DyeColor.WHITE)), x, 3, BACK - 2, bb);
        }
        placeBlock(l, b(Blocks.LECTERN).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), WIDTH - 5, 2, CHANCEL, bb);
    }

    /**
     * The courtyard: the wing's outer walls, the cloister walks round three sides behind an arcade
     * with the upper storey over it, the paved garth, its fountain and plants, the doors from the aisles.
     */
    private void courtyard(WorldGenLevel l, BoundingBox bb) {
        int z0 = BACK + 1;
        BlockState wall = b(Blocks.CALCITE), pier = b(Blocks.STONE_BRICKS), air = b(Blocks.AIR);
        box(l, bb, 0, 0, z0, WIDTH - 1, 0, SOUTH, b(Blocks.SMOOTH_STONE));
        box(l, bb, 4, 0, z0, WIDTH - 5, 0, ARCADE - 1, b(Blocks.POLISHED_ANDESITE));   // the garth's flags
        // the wing: outer walls two storeys high on a stone base course, the arcade's wall the same
        for (int x : new int[]{0, WIDTH - 1}) box(l, bb, x, 1, z0, x, 9, SOUTH, wall);
        box(l, bb, 0, 1, SOUTH, WIDTH - 1, 9, SOUTH, wall);
        for (int x : new int[]{3, WIDTH - 4}) box(l, bb, x, 1, z0, x, 9, ARCADE, wall);
        box(l, bb, 3, 1, ARCADE, WIDTH - 4, 9, ARCADE, wall);
        for (int x : new int[]{0, WIDTH - 1}) box(l, bb, x, 1, z0, x, 1, SOUTH, pier);
        box(l, bb, 0, 1, SOUTH, WIDTH - 1, 1, SOUTH, pier);
        // outside: a grey band at the upper floor, and the upper storey's pointed windows as on the church
        for (int x : new int[]{0, WIDTH - 1}) {
            box(l, bb, x, 4, z0, x, 4, SOUTH, b(Blocks.POLISHED_ANDESITE));
            for (int z : new int[]{z0 + 3, z0 + 8}) sideWindow(l, bb, x, z, 6, 7);
        }
        box(l, bb, 0, 4, SOUTH, WIDTH - 1, 4, SOUTH, b(Blocks.POLISHED_ANDESITE));
        for (int x : new int[]{3, WIDTH - 4}) endWindow(l, bb, x, SOUTH, 6, 7);
        // close the gap between the aisle roofs and the wing's upper storey
        for (int x : new int[]{0, WIDTH - 1}) box(l, bb, x, 8, BACK, x, 9, BACK, wall);
        for (int x : new int[]{1, WIDTH - 2}) placeBlock(l, wall, x, 9, BACK, bb);
        // the walks' ceilings (the upper floor), the closed rooms over them, the flat roof
        for (int x : new int[]{1, WIDTH - 3}) {
            box(l, bb, x, 4, z0, x + 1, 4, SOUTH - 1, wall);
            box(l, bb, x, 10, z0, x + 1, 10, SOUTH - 1, wall);
        }
        box(l, bb, 1, 4, ARCADE + 1, WIDTH - 2, 4, SOUTH - 1, wall);
        box(l, bb, 1, 10, ARCADE + 1, WIDTH - 2, 10, SOUTH - 1, wall);
        BlockState roof = b(Blocks.DEEPSLATE_TILE_SLAB);
        for (int x : new int[]{0, WIDTH - 4}) box(l, bb, x, 10, z0, x + 3, 10, SOUTH, roof);
        box(l, bb, 0, 10, ARCADE, WIDTH - 1, 10, SOUTH, roof);
        // the arcade down each side: piers, round-headed openings, a window over each
        for (int x : new int[]{3, WIDTH - 4}) {
            Direction out = x == 3 ? Direction.EAST : Direction.WEST;
            for (int z = z0; z < ARCADE; z += 3) {   // openings z..z+1, a pier at z+2 (the church wall before the first)
                box(l, bb, x, 1, z, x, 2, z + 1, air);
                placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.NORTH), x, 3, z, bb);
                placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH), x, 3, z + 1, bb);
                box(l, bb, x, 6, z, x, 7, z + 1, b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true));
                box(l, bb, x, 1, z + 2, x, 3, z + 2, pier);
                hangingLantern(l, bb, x == 3 ? 2 : WIDTH - 3, 3, z + 1);
                vines(l, bb, x + out.getStepX(), z + 2, out.getOpposite());
            }
            box(l, bb, x, 1, ARCADE, x, 4, ARCADE, pier);   // the corner pier
        }
        // along the south side: two openings three wide between the corner piers and a middle one
        for (int x0 : new int[]{4, MID + 1}) {
            box(l, bb, x0, 1, ARCADE, x0 + 2, 3, ARCADE, air);
            placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.WEST), x0, 3, ARCADE, bb);
            placeBlock(l, upsideDown(Blocks.STONE_BRICK_STAIRS, Direction.EAST), x0 + 2, 3, ARCADE, bb);
            box(l, bb, x0 + 1, 6, ARCADE, x0 + 1, 7, ARCADE, b(Blocks.GLASS_PANE).setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
            hangingLantern(l, bb, x0 + 1, 3, ARCADE + 1);
        }
        box(l, bb, MID, 1, ARCADE, MID, 3, ARCADE, pier);
        box(l, bb, 3, 4, ARCADE, WIDTH - 4, 4, ARCADE, pier);
        for (int x : new int[]{3, WIDTH - 4}) box(l, bb, x, 4, z0, x, 4, ARCADE, pier);   // the band over the arches
        vines(l, bb, MID, ARCADE - 1, Direction.SOUTH);
        // doors from the aisles into the walks
        for (int x : new int[]{1, WIDTH - 2}) {
            BlockState d = b(Blocks.DARK_OAK_DOOR).setValue(DoorBlock.FACING, Direction.SOUTH);
            placeBlock(l, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), x, 1, BACK, bb);
            placeBlock(l, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), x, 2, BACK, bb);
        }
        // the fountain: an eight-sided basin, a column in it, the leafy plant on top
        int fz = (z0 + ARCADE - 1) / 2;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                int r = Math.max(Math.abs(dx), Math.abs(dz));
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                if (r == 2) placeBlock(l, b(Blocks.STONE_BRICK_SLAB), MID + dx, 1, fz + dz, bb);
                else placeBlock(l, b(Blocks.WATER), MID + dx, 0, fz + dz, bb);
            }
        placeBlock(l, b(Blocks.CHISELED_STONE_BRICKS), MID, 0, fz, bb);
        placeBlock(l, b(Blocks.STONE_BRICK_WALL), MID, 1, fz, bb);
        placeBlock(l, b(Blocks.FLOWERING_AZALEA_LEAVES).setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), MID, 2, fz, bb);
        // potted plants in the garth's corners and along the arcade
        Block[] pots = {Blocks.POTTED_FERN, Blocks.POTTED_AZALEA, Blocks.POTTED_RED_TULIP, Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_ALLIUM};
        int[][] spots = {{4, z0}, {WIDTH - 5, z0}, {4, ARCADE - 1}, {WIDTH - 5, ARCADE - 1}, {4, z0 + 4}, {WIDTH - 5, z0 + 7}, {MID - 2, ARCADE - 1}};
        for (int i = 0; i < spots.length; i++) placeBlock(l, b(pots[i % pots.length]), spots[i][0], 1, spots[i][1], bb);
    }

    /** Vines up a pier's face, hanging on the side {@code toward} (from the vine's block). */
    private void vines(WorldGenLevel l, BoundingBox bb, int x, int z, Direction toward) {
        BlockState v = b(Blocks.VINE).setValue(net.minecraft.world.level.block.VineBlock.getPropertyForFace(toward), true);
        box(l, bb, x, 1, z, x, 3, z, v);
    }

    /** Each of the clergy is placed by the one chunk that holds their post. */
    private <T extends Mob> void station(WorldGenLevel l, BoundingBox bb, EntityType<T> type, int x, int z) {
        BlockPos pos = getWorldPos(x, 1, z);
        if (!bb.isInside(pos)) return;
        T mob = type.create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (mob == null) return;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        l.addFreshEntity(mob);
    }
}
