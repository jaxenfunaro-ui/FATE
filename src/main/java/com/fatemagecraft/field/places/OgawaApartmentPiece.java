package com.fatemagecraft.field.places;

import com.fatemagecraft.field.Hounouden;
import com.fatemagecraft.field.SourenAraya;
import com.fatemagecraft.field.WorkshopBlockEntity;
import com.fatemagecraft.matou.Puppet;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The Ogawa Apartment (小川マンション) in Kayamihama, Mifune City (Spatial magecraft step 6). Canon (TYPE-MOON wiki,
 * "Souren Araya"): Araya "used Touko's architecture blueprint to create the Ogawa Apartment", "a cylindrical ten story
 * building with five rooms on the east and west sides". "The apartment walls had been inscribed with strange patterns",
 * and it "uses repetitive patterns and coloring". "The Puppets live on one side, and the other side, hidden by a rotating
 * elevator, is used to store their original corpses." It holds his Workshop, Hounouden Rokujyuyonshou ({@link Hounouden});
 * Tomoe reached "Araya's workshop through the sewers", and Araya waited on the 10th floor.
 * <p>
 * Built here: a white cylinder of {@link #FLOORS} storeys, banded and inscribed in a repeating pattern, a central elevator
 * shaft (a ladder) that opens only to the west, five rooms a floor in each wing; Puppet residents ({@link #resident}) in the
 * west wing, the east wing sealed and empty behind the shaft (no corpses are kept); a sewer under the front that climbs
 * into the shaft; and on the 10th floor an open hall, the yin and yang of the Ryougi on its floor, where the Workshop Core
 * stands already Hounouden, held by Araya ({@link SourenAraya#OWNER}), and Araya himself waits.
 * <p>
 * [gap-fill] The radius and storey height, the window and wall patterns, the room interiors (the same bed and rug in every
 * puppet room, the repetition canon names), one resident a floor on floors 2 to 9 (ordinary villagers marked as his
 * puppets with the Matou {@link Puppet} marker), the shaft as a ladder, the sewer's course, the taijitu floor, and where
 * on the 10th floor the core and Araya stand. Being a Workshop Core's box, the Hounouden reaches only the top floors.
 * Where and how rarely it generates is set in its structure JSONs (plains and meadows, spacing 96).
 */
public class OgawaApartmentPiece extends PlacePiece {
    /** The cylinder's radius, its centre (on both axes), storey height and storeys. */
    public static final int R = 12, C = 13, STORY = 4, FLOORS = 10, TOP = FLOORS * STORY;
    public static final int WIDTH = 2 * C + 1, HEIGHT = TOP + 3, LENGTH = 2 * C + 1;
    /** The sewer's floor (water runs down its middle) and the walls between the rooms, as offsets from the centre. */
    public static final int SEWER = -5;
    private static final int[] PARTITIONS = {-7, -2, 3, 8}, ROOM_ROWS = {-8, -4, 0, 4, 9};

    public OgawaApartmentPiece(RandomSource random, int west, int north) {
        super(ModStructures.OGAWA_APARTMENT_PIECE.get(), random, west, north, WIDTH, HEIGHT, LENGTH);
    }

    public OgawaApartmentPiece(CompoundTag tag) {
        super(ModStructures.OGAWA_APARTMENT_PIECE.get(), tag);
    }

    @Override
    protected BlockPos coreAt() {
        return new BlockPos(C - 6, TOP - STORY + 1, C);
    }

    /** Where Araya waits on the 10th floor, local. */
    public static BlockPos homeAt() {
        return new BlockPos(C - 8, TOP - STORY + 1, C);
    }

    /** A local position in the world. */
    public BlockPos at(int x, int y, int z) {
        return getWorldPos(x, y, z);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox bb, ChunkPos chunkPos, BlockPos referencePos) {
        super.postProcess(l, structures, generator, random, bb, chunkPos, referencePos);
        if (bb.isInside(core()) && l.getBlockEntity(core()) instanceof WorkshopBlockEntity w) {
            w.bestow(SourenAraya.OWNER, SourenAraya.NAME);
            w.setDeaths(Hounouden.DEATHS);   // the 64 families were already led to their deaths
        }
    }

    @Override
    protected void build(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        ground(l, bb, b(Blocks.STONE), b(Blocks.GRASS_BLOCK), HEIGHT);
        sewer(l, bb);
        for (int x = 0; x < WIDTH; x++)
            for (int z = 0; z < LENGTH; z++) {
                int dx = x - C, dz = z - C, d2 = dx * dx + dz * dz;
                if (d2 > (R + 0.5) * (R + 0.5)) continue;
                boolean shell = d2 > (R - 0.5) * (R - 0.5);
                for (int y = 0; y <= TOP + 1; y++) placeBlock(l, cell(dx, dz, y, shell), x, y, z, bb);
            }
        // the way in at the front, the shaft's ladder from the sewer to the 10th floor
        box(l, bb, C, 1, C - R, C, 2, C - R, b(Blocks.AIR));
        box(l, bb, C + 1, SEWER + 1, C, C + 1, TOP - 1, C, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.WEST));
        for (int s = 1; s < FLOORS - 1; s++) residents(l, bb, s);
        araya(l, bb);
    }

    /** What stands at one point of the cylinder: floor, shell, shaft, wing walls, rooms, or air. */
    private BlockState cell(int dx, int dz, int y, boolean shell) {
        int s = y / STORY, in = y % STORY;
        boolean top = s == FLOORS - 1;
        if (y == TOP + 1) return shell ? b(Blocks.SMOOTH_STONE_SLAB) : b(Blocks.AIR);
        if (y == TOP) return !shell && Math.floorMod(dx + dz, 6) == 0 ? b(Blocks.SEA_LANTERN) : b(Blocks.SMOOTH_STONE);
        if (shell) return in == 0 ? b(Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY))
                : in == 2 && Math.floorMod(dx * 3 + dz * 5, 3) == 0 ? pane(Blocks.GLASS_PANE, Math.abs(dx) > Math.abs(dz))
                : in == 3 && Math.floorMod(dx + dz, 2) == 0 ? b(Blocks.CHISELED_STONE_BRICKS) : b(Blocks.CONCRETE.pick(DyeColor.WHITE));
        int ring = Math.max(Math.abs(dx), Math.abs(dz));
        if (in == 0) {   // a floor: solid, but for the ladder's hole; the 10th floor laid with the Ryougi
            if (dx == 1 && dz == 0) return b(Blocks.AIR);
            if (y > 0 && s == FLOORS - 1) return taijitu(dx, dz);
            return y == 0 ? b(Blocks.POLISHED_ANDESITE) : b(Blocks.SMOOTH_STONE);
        }
        if (ring == 2) return dx == -2 && dz == 0 && in < 3 ? b(Blocks.AIR) : b(Blocks.POLISHED_BLACKSTONE_BRICKS);   // the shaft, open west
        if (ring < 2 || top || s == 0) return b(Blocks.AIR);
        if (dx == 3 || dx == -4) {   // the wings' walls: the west one has a door to each room, the east one none
            boolean door = dx == -4 && in < 3 && java.util.Arrays.stream(ROOM_ROWS).anyMatch(r -> r == dz);
            return door ? b(Blocks.AIR) : pattern(dx, dz, y);
        }
        if ((dx > 3 || dx < -4) && java.util.Arrays.stream(PARTITIONS).anyMatch(p -> p == dz)) return pattern(dx, dz, y);
        return b(Blocks.AIR);
    }

    /** The strange patterns inscribed on the walls, the same over and over. */
    private static BlockState pattern(int dx, int dz, int y) {
        int k = Math.floorMod(dx + dz + 2 * y, 4);
        return k == 0 ? b(Blocks.CHISELED_STONE_BRICKS) : k == 2 ? b(Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY)) : b(Blocks.CONCRETE.pick(DyeColor.WHITE));
    }

    /** The 10th floor: yin and yang, white and black, around the shaft. */
    private static BlockState taijitu(int dx, int dz) {
        double h = R / 2.0;
        boolean yang = (dx * dx + (dz + h) * (dz + h) <= h * h) || !(dx * dx + (dz - h) * (dz - h) <= h * h) && dx < 0;
        double eyeA = dx * dx + (dz + h) * (dz + h), eyeB = dx * dx + (dz - h) * (dz - h);
        if (eyeA <= 2) yang = false;
        if (eyeB <= 2) yang = true;
        return yang ? b(Blocks.CONCRETE.pick(DyeColor.WHITE)) : b(Blocks.CONCRETE.pick(DyeColor.BLACK));
    }

    /** The sewer: a brick tunnel under the front, a manhole down at its mouth, water in its channel, ending at the shaft. */
    private void sewer(WorldGenLevel l, BoundingBox bb) {
        for (int z = 0; z <= C + 1; z++)
            for (int x = C - 2; x <= C + 2; x++)
                for (int y = SEWER; y <= -1; y++) {
                    boolean wall = x == C - 2 || x == C + 2 || y == SEWER || y == -1 || z == 0 || z == C + 1;
                    BlockState s = !wall ? b(Blocks.AIR) : worn(x, y, z, 4) ? b(Blocks.MOSSY_STONE_BRICKS) : b(Blocks.STONE_BRICKS);
                    if (y == SEWER && x == C && z > 0 && z <= C) s = b(Blocks.WATER);
                    placeBlock(l, s, x, y, z, bb);
                }
        box(l, bb, C - 1, SEWER + 1, 1, C - 1, 0, 1, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH));
    }

    /** One floor of the puppet wing: the same room five times, and one resident. */
    private void residents(WorldGenLevel l, BoundingBox bb, int s) {
        int y = s * STORY + 1;
        BlockState bed = b(Blocks.BED.pick(DyeColor.LIGHT_GRAY)).setValue(HorizontalDirectionalBlock.FACING, Direction.WEST);
        for (int row : ROOM_ROWS) {
            int z = C + row;
            placeBlock(l, bed.setValue(BedBlock.PART, BedPart.FOOT), C - 6, y, z, bb);
            placeBlock(l, bed.setValue(BedBlock.PART, BedPart.HEAD), C - 7, y, z, bb);
            placeBlock(l, b(Blocks.CARPET.pick(DyeColor.GRAY)), C - 5, y, z, bb);
            placeBlock(l, b(Blocks.SEA_LANTERN), C - 5, y + STORY - 1, z, bb);
        }
        placeBlock(l, b(Blocks.SEA_LANTERN), C - 3, y + STORY - 1, C - 6, bb);
        placeBlock(l, b(Blocks.SEA_LANTERN), C - 3, y + STORY - 1, C + 6, bb);
        resident(l, bb, getWorldPos(C - 5, y, C + ROOM_ROWS[s % ROOM_ROWS.length]));
    }

    /** A Puppet living in one of the rooms, keeping to it. */
    private static void resident(WorldGenLevel l, BoundingBox bb, BlockPos pos) {
        if (!bb.isInside(pos)) return;
        Villager v = EntityTypes.VILLAGER.create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (v == null) return;
        v.setPersistenceRequired();
        v.setData(ModAttachments.PUPPET, new Puppet(SourenAraya.OWNER.toString(), false, 0));
        v.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        v.setHomeTo(pos, 6);
        l.addFreshEntity(v);
    }

    /** Araya waits on the 10th floor; his spare bodies wake there too. */
    private void araya(WorldGenLevel l, BoundingBox bb) {
        BlockPos home = getWorldPos(homeAt().getX(), homeAt().getY(), homeAt().getZ());
        if (!bb.isInside(home)) return;
        SourenAraya a = ModEntities.SOUREN_ARAYA.get().create(l.getLevel(), EntitySpawnReason.STRUCTURE);
        if (a == null) return;
        a.snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
        a.setHome(home);
        l.addFreshEntity(a);
    }
}
