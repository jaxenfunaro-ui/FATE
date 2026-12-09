package com.fatemagecraft.association;

import com.fatemagecraft.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * The Clock Tower's college town: the walled quad round Mystile ({@link CampusPiece}) in the middle
 * of a ring road, and round that the town ({@link TownPiece}): a high street of shops north of the
 * gate, research buildings old and new, the library, the dining hall and two college houses.
 * Canon: the town "looks like a normal old university", "a juxtaposition of contemporary and
 * medieval architecture", with dormitories, "over a hundred research buildings" and "the business
 * districts that supply the residents" (TYPE-MOON wiki, "Clock Tower": Campus). The plan and every
 * building in it are gap-fills.
 */
public class CampusStructure extends Structure {
    public static final MapCodec<CampusStructure> CODEC = simpleCodec(CampusStructure::new);
    /** The whole site, square; the quad's corner in it. */
    public static final int SITE = 125, QUAD = 32;

    public CampusStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX(), z = context.chunkPos().getMinBlockZ();
        // eleven pieces share one ground: only where the whole site is level enough for the beard to even out
        var ground = com.fatemagecraft.util.GroundedPiece.ground(context, x, z, x + SITE - 1, z + SITE - 1, 5,
                com.fatemagecraft.util.GroundedPiece.MAX_SPREAD, 2);   // a brook across 125 blocks is fine (dry-only made it very rare); a lake is not
        if (ground.isEmpty()) return Optional.empty();
        int y = ground.getAsInt();
        Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        return Optional.of(new GenerationStub(new BlockPos(x + SITE / 2, y, z + SITE / 2), builder -> layout(builder::addPiece, x, y, z, dir)));
    }

    /**
     * Lays the town out on the site whose north-west corner is (x, z), its ground at y, turned by
     * {@code dir} as a whole: every piece shares the turn, so their site-local plan holds.
     */
    public static void layout(Consumer<StructurePiece> add, int x, int y, int z, Direction dir) {
        Site site = new Site(x, z, dir);
        int[] q = site.corner(QUAD, QUAD, CampusPiece.SIZE, CampusPiece.SIZE);
        add.accept(new CampusPiece(q[0], y, q[1], dir));
        int[] s = site.corner(0, 0, SITE, SITE);
        add.accept(new TownPiece(TownPiece.Kind.STREETS, Direction.NORTH, s[0], y, s[1], dir));
        int far = QUAD + CampusPiece.SIZE + 6;   // past the quad and the ring road
        place(add, site, y, TownPiece.Kind.SHOPS, Direction.EAST, 39, 1);
        place(add, site, y, TownPiece.Kind.SHOPS, Direction.WEST, 66, 1);
        place(add, site, y, TownPiece.Kind.RESEARCH, Direction.SOUTH, 4, 2);
        place(add, site, y, TownPiece.Kind.MODERN, Direction.SOUTH, far + 2, 4);
        // three plans, picked from the site (gap-fills): as laid out; the library and the dining hall
        // trading sides; and that with the north row's laboratories and colleges trading places too
        int v = com.fatemagecraft.util.GroundedPiece.variant(x, z, 3);
        place(add, site, y, v == 0 ? TownPiece.Kind.LIBRARY : TownPiece.Kind.DINING, Direction.EAST, 2, 40);
        place(add, site, y, v == 0 ? TownPiece.Kind.DINING : TownPiece.Kind.LIBRARY, Direction.WEST, far, 40);
        place(add, site, y, TownPiece.Kind.COLLEGE, Direction.NORTH, 34, far + 2);
        place(add, site, y, v == 2 ? TownPiece.Kind.RESEARCH : TownPiece.Kind.COLLEGE, Direction.NORTH, 66, far + 2);
        place(add, site, y, v == 2 ? TownPiece.Kind.COLLEGE : TownPiece.Kind.RESEARCH, Direction.NORTH, 4, far + 2);
    }

    /** A building whose front faces {@code front} (site-local), its corner at site-local (lx, lz). */
    private static void place(Consumer<StructurePiece> add, Site site, int y, TownPiece.Kind kind, Direction front, int lx, int lz) {
        boolean alongZ = front.getAxis() == Direction.Axis.X;   // a front on the east or west side runs north to south
        int w = alongZ ? kind.depth : kind.width, d = alongZ ? kind.width : kind.depth;
        int[] c = site.corner(lx, lz, w, d);
        add.accept(new TownPiece(kind, front, c[0], y, c[1], site.dir));
    }

    /** The site's frame: site-local rectangles to the world corner a piece of the same turn needs. */
    private record Site(int x, int z, Direction dir) {
        int wx(int lx, int lz) {
            return switch (dir) {
                case WEST -> x + SITE - 1 - lz;
                case EAST -> x + lz;
                default -> x + lx;
            };
        }

        int wz(int lx, int lz) {
            return switch (dir) {
                case NORTH -> z + SITE - 1 - lz;
                case WEST, EAST -> z + lx;
                default -> z + lz;
            };
        }

        int[] corner(int lx, int lz, int w, int d) {
            int ax = wx(lx, lz), bx = wx(lx + w - 1, lz + d - 1), az = wz(lx, lz), bz = wz(lx + w - 1, lz + d - 1);
            return new int[]{Math.min(ax, bx), Math.min(az, bz)};
        }
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.CAMPUS.get();
    }
}
