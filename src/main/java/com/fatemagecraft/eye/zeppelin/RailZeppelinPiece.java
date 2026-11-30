package com.fatemagecraft.eye.zeppelin;

import com.fatemagecraft.FateMagecraft;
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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The halted Rail Zeppelin, after Lord El-Melloi II Case Files (TYPE-MOON wiki "Rail Zeppelin";
 * "Rail Zeppelin schema.jpg" from Volume 4; "Rail Zeppelin anime (version 1).jpg"). Canon runs
 * twelve cars: a three-car locomotive section, a dining car, a lobby car, five guest cars and two
 * freight cars ending in a rear deck, the second carriage being the Pandemonium Room where the
 * auction is held, "its inner walls crammed with glass cylinders containing more than ten
 * thousand eyeballs". Here they are cut to seven, in the schema's order: the black locomotive
 * (a Y-shaped ridge between two hooked blue light strips under one headlight), the Pandemonium
 * Room, the dining car, the lobby car where the conductor Rodin keeps the trade, two sleeper
 * (guest) cars of compartments off a side corridor, and a freight car with the rear deck.
 * Local axes: x across (0..8, body 1..7), y up (0 ballast, 1 rail, 2 floor), z along (nose at low z).
 */
public class RailZeppelinPiece extends ScatteredFeaturePiece {
    public static final int WIDTH = 9, HEIGHT = 10, LENGTH = 122;
    public static final ResourceKey<LootTable> FREIGHT = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "chests/rail_zeppelin"));
    private static final int LOCO = 3, LOCO_END = 22, CAR = 15;
    private enum Car { PANDEMONIUM, DINING, LOBBY, GUEST, GUEST2, FREIGHT }
    /** First z of each carriage, one gangway block after the one before. */
    private static int start(Car c) { return LOCO_END + 2 + c.ordinal() * (CAR + 1); }

    private boolean spawnedConductor;

    public RailZeppelinPiece(RandomSource random, int west, int north) {
        super(ModStructures.RAIL_ZEPPELIN_PIECE.get(), west, 64, north, WIDTH, HEIGHT, LENGTH, getRandomHorizontalDirection(random));
    }

    public RailZeppelinPiece(CompoundTag tag) {
        super(ModStructures.RAIL_ZEPPELIN_PIECE.get(), tag);
        spawnedConductor = tag.getBooleanOr("Conductor", false);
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

    private static BlockState stair(Block block, Direction back) {
        return block.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    /** A dark oak chair whose sitter looks {@code toward}. */
    private void chair(WorldGenLevel l, BoundingBox bb, int x, int y, int z, Direction toward) {
        placeBlock(l, stair(Blocks.DARK_OAK_STAIRS, toward.getOpposite()), x, y, z, bb);
    }

    /** A small table: a fence post under a white cloth. */
    private void table(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        placeBlock(l, b(Blocks.DARK_OAK_FENCE), x, y, z, bb);
        placeBlock(l, b(Blocks.CARPET.white()), x, y + 1, z, bb);
    }

    private void hangingLantern(WorldGenLevel l, BoundingBox bb, int x, int y, int z) {
        placeBlock(l, b(Blocks.LANTERN).setValue(LanternBlock.HANGING, true), x, y, z, bb);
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
            for (int z = 0; z < LENGTH; z++) fillColumnDown(l, b(Blocks.GRAVEL), x, 0, z, bb);
        BlockState sleeper = b(Blocks.STRIPPED_SPRUCE_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int z = 0; z < LENGTH; z += 2) box(l, bb, 1, 0, z, 7, 0, z, sleeper);
        box(l, bb, 4, 1, 0, 4, 1, LENGTH - 1, b(Blocks.RAIL));

        locomotive(l, bb);
        pandemonium(l, bb);
        dining(l, bb);
        lobby(l, bb);
        guest(l, bb, start(Car.GUEST));
        guest(l, bb, start(Car.GUEST2));
        freight(l, bb, random);
        gangway(l, bb, LOCO_END + 1);
        for (Car c : Car.values()) if (c != Car.FREIGHT) gangway(l, bb, start(c) + CAR);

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

    /** The black locomotive, its face at z = LOCO. */
    private void locomotive(WorldGenLevel l, BoundingBox bb) {
        BlockState black = b(Blocks.POLISHED_BLACKSTONE);
        BlockState seam = b(Blocks.POLISHED_BLACKSTONE_BRICKS);
        BlockState ridge = b(Blocks.POLISHED_BASALT);
        BlockState blue = b(Blocks.SEA_LANTERN);
        for (int z : new int[]{LOCO + 2, LOCO + 9, LOCO + 15}) bogie(l, bb, z);
        box(l, bb, 1, 2, LOCO, 7, 7, LOCO_END, black);
        box(l, bb, 2, 8, LOCO + 1, 6, 8, LOCO_END, b(Blocks.POLISHED_BLACKSTONE_SLAB));
        for (int z = LOCO + 4; z < LOCO_END; z += 4) {             // plate seams
            box(l, bb, 1, 2, z, 1, 7, z, seam);
            box(l, bb, 7, 2, z, 7, 7, z, seam);
        }
        box(l, bb, 1, 3, LOCO + 1, 7, 3, LOCO_END, b(Blocks.CHISELED_POLISHED_BLACKSTONE)); // waist band
        // the face: the Y-shaped ridge, the two blue strips hooking inward at the foot, the headlight
        box(l, bb, 1, 2, LOCO, 7, 7, LOCO, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, 4, 2, LOCO, 4, 6, LOCO, ridge);
        placeBlock(l, ridge, 3, 7, LOCO, bb);
        placeBlock(l, ridge, 5, 7, LOCO, bb);
        box(l, bb, 2, 3, LOCO, 2, 6, LOCO, blue);
        box(l, bb, 6, 3, LOCO, 6, 6, LOCO, blue);
        placeBlock(l, blue, 3, 3, LOCO, bb);
        placeBlock(l, blue, 5, 3, LOCO, bb);
        box(l, bb, 3, 8, LOCO, 5, 8, LOCO, b(Blocks.POLISHED_BLACKSTONE_SLAB));
        placeBlock(l, b(Blocks.PEARLESCENT_FROGLIGHT), 4, 8, LOCO, bb);
        box(l, bb, 1, 1, LOCO, 7, 1, LOCO, stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH)); // skirt
        // the cab behind the face, with side windows; vents along the engine; a corridor to the back door
        box(l, bb, 2, 3, LOCO + 1, 6, 6, LOCO + 4, b(Blocks.AIR));
        box(l, bb, 1, 5, LOCO + 1, 1, 6, LOCO + 3, b(Blocks.TINTED_GLASS));
        box(l, bb, 7, 5, LOCO + 1, 7, 6, LOCO + 3, b(Blocks.TINTED_GLASS));
        box(l, bb, 2, 2, LOCO + 1, 6, 2, LOCO + 4, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, 2, 3, LOCO + 1, 6, 3, LOCO + 1, b(Blocks.POLISHED_BLACKSTONE_SLAB)); // the driver's desk
        chair(l, bb, 4, 3, LOCO + 3, Direction.NORTH);
        hangingLantern(l, bb, 4, 6, LOCO + 2);
        box(l, bb, 1, 5, LOCO + 6, 1, 5, LOCO_END - 2, b(Blocks.IRON_BARS));
        box(l, bb, 7, 5, LOCO + 6, 7, 5, LOCO_END - 2, b(Blocks.IRON_BARS));
        box(l, bb, 2, 3, LOCO + 5, 2, 4, LOCO_END - 1, b(Blocks.AIR));
        box(l, bb, 2, 3, LOCO_END - 1, 4, 4, LOCO_END - 1, b(Blocks.AIR));
        box(l, bb, 4, 3, LOCO_END, 4, 4, LOCO_END, b(Blocks.AIR));
    }

    /** A dark-grey carriage shell from {@code z0}: floor, end walls with doors, rounded roof, side doors. */
    private void shell(WorldGenLevel l, BoundingBox bb, int z0) {
        int z1 = z0 + CAR - 1;
        bogie(l, bb, z0 + 2);
        bogie(l, bb, z1 - 3);
        box(l, bb, 1, 2, z0, 7, 2, z1, b(Blocks.POLISHED_DEEPSLATE));
        box(l, bb, 1, 3, z0, 7, 6, z1, b(Blocks.DEEPSLATE_TILES));
        box(l, bb, 1, 6, z0, 7, 6, z1, b(Blocks.POLISHED_DEEPSLATE));
        box(l, bb, 2, 3, z0 + 1, 6, 6, z1 - 1, b(Blocks.AIR));
        box(l, bb, 2, 2, z0 + 1, 6, 2, z1 - 1, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, 1, 7, z0, 1, 7, z1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST));
        box(l, bb, 7, 7, z0, 7, 7, z1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST));
        box(l, bb, 2, 7, z0, 6, 7, z1, b(Blocks.POLISHED_DEEPSLATE));
        box(l, bb, 3, 8, z0, 5, 8, z1, b(Blocks.POLISHED_DEEPSLATE_SLAB));
        box(l, bb, 4, 3, z0, 4, 4, z0, b(Blocks.AIR));
        box(l, bb, 4, 3, z1, 4, 4, z1, b(Blocks.AIR));
        door(l, bb, 1, 3, z0 + 1, Direction.EAST);
        door(l, bb, 7, 3, z0 + 1, Direction.WEST);
    }

    /** Pairs of windows along one side ({@code x} 1 or 7), from z0 to z1. */
    private void windows(WorldGenLevel l, BoundingBox bb, int x, int z0, int z1) {
        for (int z = z0; z <= z1; z++)
            if ((z - z0) % 3 != 2) box(l, bb, x, 4, z, x, 5, z, b(Blocks.GLASS));
    }

    /** The covered walk between two cars at {@code z}. */
    private void gangway(WorldGenLevel l, BoundingBox bb, int z) {
        BlockState bellows = b(Blocks.WOOL.black());
        box(l, bb, 3, 2, z, 5, 2, z, b(Blocks.POLISHED_DEEPSLATE));
        box(l, bb, 3, 3, z, 5, 6, z, bellows);
        box(l, bb, 4, 3, z, 4, 4, z, b(Blocks.AIR));
    }

    /** The Pandemonium Room: no windows, walls of glass cylinders full of eyes, seats facing Leandra's lectern. */
    private void pandemonium(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.PANDEMONIUM), z1 = z0 + CAR - 1;
        shell(l, bb, z0);
        for (int z = z0 + 2; z < z1; z += 3) {                   // panelled sides
            box(l, bb, 1, 4, z, 1, 5, z, b(Blocks.CHISELED_DEEPSLATE));
            box(l, bb, 7, 4, z, 7, 5, z, b(Blocks.CHISELED_DEEPSLATE));
        }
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
        box(l, bb, 3, 2, z0 + 1, 5, 2, z1 - 1, b(Blocks.DARK_OAK_PLANKS));
        box(l, bb, 3, 3, z0 + 1, 5, 3, z1 - 3, b(Blocks.CARPET.red()));
        for (int z = z0 + 3; z <= z1 - 5; z += 2) {
            chair(l, bb, 3, 3, z, Direction.SOUTH);
            chair(l, bb, 5, 3, z, Direction.SOUTH);
        }
        box(l, bb, 3, 3, z1 - 2, 5, 3, z1 - 1, b(Blocks.DARK_OAK_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        placeBlock(l, b(Blocks.LECTERN).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 4, 3, z1 - 2, bb);
        for (int z = z0 + 3; z < z1; z += 4) hangingLantern(l, bb, 4, 6, z);
    }

    /** The dining car: booths of two either side of the aisle, the galley at the back. */
    private void dining(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.DINING), z1 = z0 + CAR - 1;
        shell(l, bb, z0);
        windows(l, bb, 1, z0 + 2, z1 - 4);
        windows(l, bb, 7, z0 + 2, z1 - 4);
        box(l, bb, 4, 3, z0 + 1, 4, 3, z1 - 1, b(Blocks.CARPET.red()));
        for (int z = z0 + 2; z <= z1 - 6; z += 3)
            for (int x : new int[]{2, 3, 5, 6}) {
                chair(l, bb, x, 3, z, Direction.SOUTH);
                table(l, bb, x, 3, z + 1);
                chair(l, bb, x, 3, z + 2, Direction.NORTH);
                if (x == 3 || x == 5) hangingLantern(l, bb, x, 6, z + 1);
            }
        // galley: counter, then smokers and barrels
        for (int x : new int[]{2, 3, 5, 6}) {
            placeBlock(l, b(Blocks.DARK_OAK_PLANKS), x, 3, z1 - 3, bb);
            placeBlock(l, x == 2 || x == 6 ? b(Blocks.SMOKER) : b(Blocks.BARREL), x, 3, z1 - 1, bb);
        }
        placeBlock(l, b(Blocks.POTTED_RED_TULIP), 3, 4, z1 - 3, bb);
        placeBlock(l, b(Blocks.CAULDRON), 2, 3, z1 - 2, bb);
        hangingLantern(l, bb, 4, 6, z1 - 2);
    }

    /** The lobby car: red carpet, round tables down one side, a sofa and shelves down the other. */
    private void lobby(WorldGenLevel l, BoundingBox bb) {
        int z0 = start(Car.LOBBY), z1 = z0 + CAR - 1;
        shell(l, bb, z0);
        windows(l, bb, 1, z0 + 2, z1 - 1);
        windows(l, bb, 7, z0 + 2, z1 - 1);
        box(l, bb, 2, 3, z0 + 1, 6, 3, z1 - 1, b(Blocks.CARPET.red()));
        for (int z = z0 + 3; z <= z1 - 3; z += 4) {
            table(l, bb, 6, 3, z);
            chair(l, bb, 6, 3, z - 1, Direction.SOUTH);
            chair(l, bb, 6, 3, z + 1, Direction.NORTH);
            chair(l, bb, 5, 3, z, Direction.EAST);
            hangingLantern(l, bb, 4, 6, z);
        }
        for (int z = z0 + 3; z <= z0 + 6; z++) chair(l, bb, 2, 3, z, Direction.EAST);   // sofa
        box(l, bb, 2, 3, z0 + 9, 2, 5, z0 + 11, b(Blocks.BOOKSHELF));
        placeBlock(l, b(Blocks.POTTED_FERN), 2, 3, z0 + 8, bb);
        placeBlock(l, b(Blocks.POTTED_AZALEA), 2, 3, z0 + 12, bb);
    }

    /** A sleeper (guest) car: a carpeted corridor down the x = 2 side, three compartments off it. */
    private void guest(WorldGenLevel l, BoundingBox bb, int z0) {
        int z1 = z0 + CAR - 1;
        shell(l, bb, z0);
        windows(l, bb, 1, z0 + 2, z1 - 1);
        box(l, bb, 2, 3, z0 + 1, 2, 3, z1 - 1, b(Blocks.CARPET.red()));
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
            box(l, bb, 7, 4, a, 7, 5, a + 1, b(Blocks.GLASS));
        }
        box(l, bb, 3, 3, z0 + 11, 6, 6, z0 + 11, b(Blocks.DARK_OAK_PLANKS));
        hangingLantern(l, bb, 2, 6, z0 + 4);
        hangingLantern(l, bb, 2, 6, z0 + 10);
    }

    /** The freight car: a sliding side door, barrels and the cargo chest, then the rear deck. */
    private void freight(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        int z0 = start(Car.FREIGHT), z1 = z0 + CAR - 1, back = z1 - 2;
        shell(l, bb, z0);
        box(l, bb, 1, 3, z0 + 5, 1, 5, z0 + 7, b(Blocks.AIR));     // the sliding door, open
        box(l, bb, 7, 3, z0 + 5, 7, 5, z0 + 7, b(Blocks.DARK_OAK_PLANKS));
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
        box(l, bb, 1, 3, back + 1, 7, 6, z1, b(Blocks.AIR));
        box(l, bb, 1, 3, z1, 7, 3, z1, b(Blocks.DARK_OAK_FENCE));
        box(l, bb, 1, 3, back + 1, 1, 3, z1, b(Blocks.DARK_OAK_FENCE));
        box(l, bb, 7, 3, back + 1, 7, 3, z1, b(Blocks.DARK_OAK_FENCE));
        hangingLantern(l, bb, 4, 6, z1);
    }
}
