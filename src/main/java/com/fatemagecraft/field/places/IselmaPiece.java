package com.fatemagecraft.field.places;

import com.fatemagecraft.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The Twin Towers of Iselma (双貌塔イゼルマ) in the Lake District. Canon (TYPE-MOON wiki, "Twin Towers of
 * Iselma", and the Case Files manga panels): "two four-story leaning towers standing on the shores of a
 * lake", the eastern Tower of the Sun reserved for guests and the western Tower of the Moon for the
 * family, "with the family's Magical Workshop at its highest level"; the towers are a sundial and a
 * moondial, "explaining their leaning position"; about ten minutes' walk apart. The look used: tall white
 * tapering towers of filigreed stone with arched windows round the base, rising to a point.
 * Gap-fills: the walk scaled down to a dozen blocks, the towers leaning toward each other, their stories
 * and ladders, the furniture, the dial marks round each base, the sun and moon at their tips, and the
 * Workshop Core on the Tower of the Moon's top floor. The wiki names no Bounded Field here, so none stands.
 */
public class IselmaPiece extends PlacePiece {
    public static final int WIDTH = 48, HEIGHT = 44, LENGTH = 52;
    /** Each tower's base half-width, height to its point, story height, and lean (one block across per {@code LEAN} up). */
    public static final int R0 = 7, TOP = 40, STORY = 7, STORIES = 4, LEAN = 8, CZ = 24, DIAL = 9;
    /** The Tower of the Moon (west, family) and of the Sun (east, guests). */
    public static final Tower MOON = new Tower(10, 1, true), SUN = new Tower(37, -1, false);

    /** One tower: the x of its base's centre and which way it leans. */
    public record Tower(int cx0, int dir, boolean moon) {
        int cx(int y) { return cx0 + dir * (y / LEAN); }
        static int r(int y) { return (int) Math.round(R0 * (TOP - y) / (double) TOP); }
        /** The ladder's pillar: upright, inside every story the lean shifts. */
        int ladderX() { return cx0 + 2 * dir; }
    }

    public IselmaPiece(RandomSource random, int west, int north) {
        super(ModStructures.ISELMA_PIECE.get(), random, west, north, WIDTH, HEIGHT, LENGTH);
    }

    public IselmaPiece(CompoundTag tag) {
        super(ModStructures.ISELMA_PIECE.get(), tag);
    }

    @Override
    protected BlockPos coreAt() {
        return new BlockPos(MOON.ladderX(), (STORIES - 1) * STORY + 1, CZ - 1);
    }

    @Override
    protected void build(WorldGenLevel l, BoundingBox bb, RandomSource random) {
        ground(l, bb, b(Blocks.STONE), b(Blocks.GRASS_BLOCK), HEIGHT);
        lake(l, bb);
        box(l, bb, MOON.cx0(), 0, CZ - DIAL - 2, SUN.cx0(), 0, CZ - DIAL - 2, b(Blocks.GRAVEL));
        for (Tower t : new Tower[]{MOON, SUN}) {
            tower(l, bb, t);
            dial(l, bb, t);
            furnish(l, bb, t);
        }
    }

    /** The lake behind the towers, its shore of sand. */
    private void lake(WorldGenLevel l, BoundingBox bb) {
        for (int x = 1; x < WIDTH - 1; x++)
            for (int z = CZ + R0 + 2; z < LENGTH - 1; z++) {
                double ex = (x - (WIDTH - 1) / 2.0) / 19.0, ez = (z - (LENGTH - 9)) / 6.5;
                double e = ex * ex + ez * ez;
                if (e < 1) {
                    box(l, bb, x, -3, z, x, 0, z, b(Blocks.WATER));
                    placeBlock(l, b(Blocks.SAND), x, -4, z, bb);
                } else if (e < 1.35) placeBlock(l, b(Blocks.SAND), x, 0, z, bb);
            }
    }

    /** A tower: a tapering white shell leaning as it rises, filigreed bands at each story, arched windows, a ladder up its pillar. */
    private void tower(WorldGenLevel l, BoundingBox bb, Tower t) {
        BlockState shell = b(Blocks.CALCITE), rib = b(Blocks.SMOOTH_QUARTZ), band = b(Blocks.CHISELED_QUARTZ_BLOCK), floor = b(Blocks.POLISHED_DIORITE);
        Block glass = Blocks.STAINED_GLASS_PANE.pick(t.moon() ? DyeColor.LIGHT_BLUE : DyeColor.YELLOW);
        for (int y = 0; y <= TOP; y++) {
            int r = Tower.r(y), c = t.cx(y);
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    boolean xFace = Math.abs(dx) == r, zFace = Math.abs(dz) == r;
                    BlockState s;
                    if (y == 0 || (xFace || zFace) && r > 0) {
                        int along = xFace ? dz : dx;
                        int inStory = y % STORY;
                        if (y == 0) s = floor;
                        else if (xFace && zFace) s = rib;
                        else if (inStory == 0) s = band;
                        else if ((inStory == 2 || inStory == 3) && Math.floorMod(along, 3) == 0 && Math.abs(along) < r - 1) s = pane(glass, xFace);
                        else s = shell;
                    } else if (r == 0) s = y < TOP ? rib : t.moon() ? b(Blocks.SEA_LANTERN) : b(Blocks.GOLD_BLOCK);
                    else s = y % STORY == 0 && y < STORIES * STORY ? floor : b(Blocks.AIR);
                    placeBlock(l, s, c + dx, y, CZ + dz, bb);
                }
            // where the shell steps in, slope the ledge left below so the tower tapers smoothly
            int pc = t.cx(y - 1), pr = y > 0 ? Tower.r(y - 1) : 0;
            for (int dx = -r - 1; dx <= r + 1 && y > 0; dx++)
                for (int dz = -r - 1; dz <= r + 1; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r + 1 || Math.max(Math.abs(c + dx - pc), Math.abs(dz)) > pr) continue;
                    BlockState slope = Math.abs(dx) == Math.abs(dz) ? b(Blocks.SMOOTH_QUARTZ_SLAB)
                            : stair(Blocks.SMOOTH_QUARTZ_STAIRS, Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : (dz > 0 ? Direction.NORTH : Direction.SOUTH));
                    placeBlock(l, slope, c + dx, y, CZ + dz, bb);
                }
        }
        placeBlock(l, b(Blocks.END_ROD), t.cx(TOP + 1), TOP + 1, CZ, bb);
        // the arched door in the front face
        for (int y = 1; y <= 3; y++) box(l, bb, t.cx0() - 1, y, CZ - R0 - 1, t.cx0() + 1, y, CZ - Tower.r(y), b(Blocks.AIR));
        box(l, bb, t.cx0() - 1, 3, CZ - Tower.r(3), t.cx0() + 1, 3, CZ - Tower.r(3), b(Blocks.CHISELED_QUARTZ_BLOCK));
        box(l, bb, t.cx0(), 3, CZ - Tower.r(3), t.cx0(), 3, CZ - Tower.r(3), b(Blocks.AIR));
        // the ladder up the stories, on an upright pillar the lean never leaves behind
        int top = (STORIES - 1) * STORY + 1, x = t.ladderX();
        box(l, bb, x, 1, CZ, x, top, CZ, b(Blocks.QUARTZ_PILLAR));
        box(l, bb, x, 1, CZ + 1, x, top, CZ + 1, b(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH));
    }

    /** The dial's hour marks in a half ring before the tower: gold-stone for the sun, quartz for the moon. */
    private void dial(WorldGenLevel l, BoundingBox bb, Tower t) {
        BlockState mark = t.moon() ? b(Blocks.CHISELED_QUARTZ_BLOCK) : b(Blocks.CHISELED_SANDSTONE);
        for (int a = 0; a <= 180; a += 15) {
            double rad = Math.toRadians(a);
            int x = t.cx0() + (int) Math.round(DIAL * Math.cos(rad)), z = CZ - (int) Math.round(DIAL * Math.sin(rad));
            placeBlock(l, mark, x, 1, z, bb);
            placeBlock(l, a % 45 == 0 ? b(Blocks.LANTERN) : b(Blocks.AIR), x, 2, z, bb);
        }
    }

    /** The Sun's rooms are for guests (beds), the Moon's for the family (books), its top the family's Workshop. */
    private void furnish(WorldGenLevel l, BoundingBox bb, Tower t) {
        for (int s = 0; s < STORIES; s++) {
            int y = s * STORY + 1, c = t.cx(y), r = Tower.r(y + 2) - 1;
            placeBlock(l, b(Blocks.LANTERN), c - r * t.dir(), y, CZ - r + 1, bb);
            if (s == STORIES - 1) {
                if (t.moon()) placeBlock(l, b(Blocks.LECTERN), c - t.dir(), y, CZ + 1, bb);
                continue;
            }
            if (t.moon()) {
                box(l, bb, c - 3 * t.dir(), y, CZ - 2, c - 3 * t.dir(), y + 1, CZ + 2, b(Blocks.BOOKSHELF));
            } else {
                BlockState bed = b(Blocks.BED.pick(DyeColor.WHITE)).setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
                placeBlock(l, bed.setValue(BedBlock.PART, BedPart.FOOT), c + 3, y, CZ - 2, bb);
                placeBlock(l, bed.setValue(BedBlock.PART, BedPart.HEAD), c + 3, y, CZ - 3, bb);
                placeBlock(l, b(Blocks.CARPET.pick(DyeColor.YELLOW)), c, y, CZ - 1, bb);
            }
        }
    }
}
