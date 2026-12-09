package com.fatemagecraft.association;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * The Spiritual Tomb of Albion as a place (TYPE-MOON wiki, "Spiritual Tomb of Albion"): the corpse
 * of a dragon under London, its layers from the top: the Mining City Magisfair, where miners live
 * and the Composite Workshop Criegula stands, "a combination of many magi's Magical Workshops";
 * the Great Magic Circuit, Od Vena, "Britain's Leyline cavern"; the Ancient Heart, where "the
 * Dragon's heart ... was turned into a sacrificial hearth" and "the Bounded Fields here are so
 * strong that no matter how fierce the battle, it wouldn't do a thing to the walls"; and lowest
 * the Carillon Observatory, built at the dragon's severed head, "kept 'alive' by the magical energy
 * in its eyes", where Sealing Designations are decided. Its entrances are held by the Management
 * Department, and "apart from members of the Secret Autopsy Division or people with special
 * permits, it is very difficult to leave", so those who come back pay their way out.
 *
 * <p>Gap-fills: the dimension is a cave world (Od Vena) rich in Mana, fossils and gems; Magisfair,
 * the Heart and the Observatory stand stacked at the origin, joined by a ladder shaft; the way down
 * is through the campus clerks, for registered magi from {@link #DESCENT_RANK}; the way up costs
 * {@link #ASCENT_FEE} emeralds unless the magus holds {@link #PERMIT_RANK} (a special permit); the
 * Observatory's clerk lifts a Sealing Designation for half the usual contribution.
 */
public final class AlbionTomb {
    private AlbionTomb() {}

    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "albion"));
    public static final BlockPos MAGISFAIR = new BlockPos(0, 60, 0), HEART = new BlockPos(0, 14, 0), OBSERVATORY = new BlockPos(0, -36, 0);
    public static final MagusRank DESCENT_RANK = MagusRank.COUNT, PERMIT_RANK = MagusRank.PRIDE;
    public static final int ASCENT_FEE = 16;
    /** Od Vena's labyrinth: its north-west floor corner, cells a side, the landing's marker off the shaft. */
    public static final BlockPos LABYRINTH = new BlockPos(-10, 35, 3), LABYRINTH_MARK = new BlockPos(9, 35, 0);
    public static final int CELLS = 9, CELL = 4, SPAN = CELLS * CELL + 1;

    public static boolean inAlbion(ServerPlayer p) {
        return p.level().dimension() == LEVEL;
    }

    public static boolean atObservatory(ServerPlayer p) {
        return inAlbion(p) && p.blockPosition().closerThan(OBSERVATORY, 16);
    }

    // ---- going down and coming back -------------------------------------------------------------

    /** At a campus desk: the way down, if the magus may take it; in Albion: the way up. */
    public static void offer(ServerPlayer p) {
        if (inAlbion(p)) {
            boolean permit = Admission.state(p).magusRank().ordinal() >= PERMIT_RANK.ordinal();
            p.sendSystemMessage(Component.translatable(permit ? "message.fatemagecraft.ascent_permit" : "message.fatemagecraft.ascent_offer", ASCENT_FEE)
                    .withStyle(s -> s.withColor(ChatFormatting.YELLOW).withClickEvent(new ClickEvent.RunCommand("/magus albion ascend"))));
        } else if (Campus.onGrounds(p) && Admission.state(p).magusRank().ordinal() >= DESCENT_RANK.ordinal())
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.descent_offer")
                    .withStyle(s -> s.withColor(ChatFormatting.YELLOW).withClickEvent(new ClickEvent.RunCommand("/magus albion descend"))));
    }

    public static boolean descend(ServerPlayer p) {
        String fail = inAlbion(p) ? "message.fatemagecraft.descent_already"
                : !Campus.onGrounds(p) || !Enrollment.nearClerk(p) ? "message.fatemagecraft.descent_campus"
                : Admission.state(p).magusRank().ordinal() < DESCENT_RANK.ordinal() ? "message.fatemagecraft.descent_rank" : null;
        if (fail != null) {
            p.sendSystemMessage(Component.translatable(fail, Component.translatable(DESCENT_RANK.translationKey())).withStyle(ChatFormatting.RED));
            return false;
        }
        return travelDown(p);
    }

    /** Takes the magus down to Magisfair, remembering where they left. */
    public static boolean travelDown(ServerPlayer p) {
        ServerLevel tomb = p.level().getServer().getLevel(LEVEL);
        if (tomb == null) return false;
        ensureBuilt(tomb);
        p.setData(ModAttachments.ALBION_RETURN, Optional.of(GlobalPos.of(p.level().dimension(), p.blockPosition())));
        p.teleport(new TeleportTransition(tomb, Vec3.atBottomCenterOf(MAGISFAIR.offset(0, 1, -6)), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
        tomb.playSound(null, MAGISFAIR, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 1.5f, 0.6f);
        com.fatemagecraft.vfx.MagicFx.shockwave(tomb, p.position().add(0, 0.1, 0), 3f, 0xE8DCC0);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.descended").withStyle(ChatFormatting.GOLD));
        return true;
    }

    public static boolean ascend(ServerPlayer p) {
        boolean permit = Admission.state(p).magusRank().ordinal() >= PERMIT_RANK.ordinal();
        String fail = !inAlbion(p) ? "message.fatemagecraft.ascent_not_below"
                : !Enrollment.nearClerk(p) ? "message.fatemagecraft.enroll_no_clerk"
                : !permit && !p.hasInfiniteMaterials() && Patents.count(p) < ASCENT_FEE ? "message.fatemagecraft.ascent_fee" : null;
        if (fail != null) {
            p.sendSystemMessage(Component.translatable(fail, ASCENT_FEE).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!permit && !p.hasInfiniteMaterials()) Patents.pay(p, ASCENT_FEE);
        var server = p.level().getServer();
        GlobalPos back = p.getData(ModAttachments.ALBION_RETURN).orElse(null);
        ServerLevel to = back == null ? server.overworld() : server.getLevel(back.dimension());
        if (to == null) to = server.overworld();
        BlockPos at = back != null ? back.pos() : to.getRespawnData().pos();
        p.setData(ModAttachments.ALBION_RETURN, Optional.empty());
        p.teleport(new TeleportTransition(to, Vec3.atBottomCenterOf(at), Vec3.ZERO, p.getYRot(), 0, TeleportTransition.DO_NOTHING));
        p.sendSystemMessage(Component.translatable(permit ? "message.fatemagecraft.ascended_permit" : "message.fatemagecraft.ascended")
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    // ---- the places --------------------------------------------------------------------------------

    public static void ensureBuilt(ServerLevel tomb) {
        if (!tomb.getData(ModAttachments.ALBION_BUILT)) {
            build(tomb, BlockPos.ZERO);
            tomb.setData(ModAttachments.ALBION_BUILT, true);
        } else if (!tomb.getBlockState(LABYRINTH_MARK).is(Blocks.CHISELED_DEEPSLATE)) buildLabyrinth(tomb, BlockPos.ZERO);   // an Albion built before the labyrinth
    }

    /** Builds the three places and the shaft, offset by `o` (the origin in Albion itself). */
    public static void build(ServerLevel l, BlockPos o) {
        buildMagisfair(l, o.offset(MAGISFAIR));
        buildHeart(l, o.offset(HEART));
        buildObservatory(l, o.offset(OBSERVATORY));
        buildShaft(l, o);
        buildLabyrinth(l, o);
    }

    private static void set(ServerLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, 2);
    }

    private static void box(ServerLevel l, BlockPos a, BlockPos b, BlockState s) {
        for (BlockPos p : BlockPos.betweenClosed(a, b)) set(l, p, s);
    }

    /** Hollows an ellipsoid (rx, ry, rz) about c, lining its shell with `wall` (null to leave the rock). */
    private static void cavern(ServerLevel l, BlockPos c, int rx, int ry, int rz, BlockState wall) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-rx - 1, -ry - 1, -rz - 1), c.offset(rx + 1, ry + 1, rz + 1))) {
            double dx = (p.getX() - c.getX()) / (double) rx, dy = (p.getY() - c.getY()) / (double) ry, dz = (p.getZ() - c.getZ()) / (double) rz;
            double d = dx * dx + dy * dy + dz * dz;
            double shell = 1 + 2.4 / Math.min(rx, Math.min(ry, rz));
            if (d <= 1) set(l, p, Blocks.AIR.defaultBlockState());
            else if (wall != null && d <= shell) set(l, p, wall);
        }
    }

    private static void clerk(ServerLevel l, BlockPos at) {
        var c = ModEntities.ASSOCIATION_CLERK.get().create(l, EntitySpawnReason.STRUCTURE);
        if (c == null) return;
        c.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        l.addFreshEntity(c);
    }

    private static BlockState b(net.minecraft.world.level.block.Block block) { return block.defaultBlockState(); }

    private static BlockState stair(net.minecraft.world.level.block.Block block, Direction back) {
        return block.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, back);
    }

    /** A fixed one-in-n scatter. */
    private static boolean worn(BlockPos p, int n) {
        return Math.floorMod(p.getX() * 73856093 ^ p.getY() * 19349663 ^ p.getZ() * 83492791, n) == 0;
    }

    /**
     * Ribs of the dragon's bone arching across a cavern (we are inside its corpse): in each plane
     * z = c.z + k, the shell of an ellipse (rx, ry) about c, two blocks thick.
     */
    private static void ribs(ServerLevel l, BlockPos c, int rx, int ry, int[] planes) {
        BlockState bone = ModBlocks.DRAGON_BONE.get().defaultBlockState();
        for (int k : planes)
            for (int x = -rx; x <= rx; x++)
                for (int y = 0; y <= ry; y++) {
                    double d = (x / (double) rx) * (x / (double) rx) + (y / (double) ry) * (y / (double) ry);
                    if (d <= 1 && d >= 0.82) for (int t = 0; t <= 1; t++) set(l, c.offset(x, y, k + t), bone);
                }
    }

    /**
     * Magisfair: the mining city in a great hall of the dragon's body, ribs arching overhead; a ring
     * of miners' houses, rails out to the mine mouths, the Management Branch's office, and at the
     * centre the Composite Workshop Criegula, many magi's workshops under one roof.
     */
    private static void buildMagisfair(ServerLevel l, BlockPos c) {
        cavern(l, c.above(8), 30, 14, 30, b(Blocks.DEEPSLATE));   // lined: the cave world's water stays out
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-29, -1, -29), c.offset(29, 0, 29)))
            if (p.distSqr(new BlockPos(c.getX(), p.getY(), c.getZ())) <= 28 * 28) set(l, p, b(Blocks.DEEPSLATE_BRICKS));
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-27, 0, -27), c.offset(27, 0, 27)))   // a paved street round the square
            if (Math.abs(Math.sqrt(p.distSqr(new BlockPos(c.getX(), p.getY(), c.getZ()))) - 11) < 2) set(l, p, b(Blocks.POLISHED_DEEPSLATE));
        ribs(l, c.offset(0, 0, 0), 28, 20, new int[]{-22, -12, 2, 14});
        // the miners' houses: two storeys, a timbered upper floor, a balcony, a gabled roof
        BlockState[] lower = {b(Blocks.STONE_BRICKS), b(Blocks.MUD_BRICKS), b(Blocks.DEEPSLATE_BRICKS), b(Blocks.TUFF_BRICKS)};
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * (i + 0.5) / 12;
            BlockPos h = c.offset((int) Math.round(Math.cos(a) * 19), 1, (int) Math.round(Math.sin(a) * 19));
            Direction toCentre = Direction.getApproximateNearest(c.getX() - h.getX(), 0, c.getZ() - h.getZ());
            house(l, h, toCentre, lower[i % lower.length]);
        }
        // rails from the square out to four mine mouths, each timbered, an ore heap beside it
        for (Direction d : new Direction[]{Direction.WEST, Direction.SOUTH}) {   // east is the shaft, north the office
            Direction side = d.getClockWise();
            for (int r = 9; r <= 27; r++) set(l, c.relative(d, r).above(), b(Blocks.RAIL).setValue(
                    net.minecraft.world.level.block.RailBlock.SHAPE, d.getAxis() == Direction.Axis.X
                            ? net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST : net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH));
            BlockPos mouth = c.relative(d, 28);
            for (int r = 28; r <= 33; r++)
                for (BlockPos q : BlockPos.betweenClosed(c.relative(d, r).relative(side, -2).above(), c.relative(d, r).relative(side, 2).above(4)))
                    set(l, q, b(Blocks.AIR));
            for (int r = 28; r <= 33; r++) set(l, c.relative(d, r).above(), b(Blocks.RAIL).setValue(net.minecraft.world.level.block.RailBlock.SHAPE,
                    d.getAxis() == Direction.Axis.X ? net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST
                            : net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH));
            for (int sd : new int[]{-2, 2}) for (int y = 1; y <= 4; y++) set(l, c.relative(d, 28).relative(side, sd).above(y), b(Blocks.STRIPPED_SPRUCE_LOG));
            for (int sd = -2; sd <= 2; sd++) set(l, c.relative(d, 28).relative(side, sd).above(5), b(Blocks.STRIPPED_SPRUCE_LOG).setValue(
                    net.minecraft.world.level.block.RotatedPillarBlock.AXIS, side.getAxis()));
            set(l, mouth.above(4), b(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            BlockPos heap = c.relative(d, 24).relative(side, 4).above();
            BlockState[] ores = {b(Blocks.DEEPSLATE_IRON_ORE), b(Blocks.DEEPSLATE_GOLD_ORE), b(Blocks.AMETHYST_BLOCK), b(Blocks.COBBLED_DEEPSLATE)};
            for (BlockPos q : BlockPos.betweenClosed(heap.offset(-1, 0, -1), heap.offset(1, 1, 1)))
                if (q.getY() == heap.getY() || q.equals(heap.above())) set(l, q, ores[Math.floorMod(q.getX() + q.getZ() + q.getY(), ores.length)]);
        }
        // lamp posts round the street
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            BlockPos p = c.offset((int) Math.round(Math.cos(a) * 13), 1, (int) Math.round(Math.sin(a) * 13));
            box(l, p, p.above(2), b(Blocks.DARK_OAK_FENCE));
            set(l, p.above(3), b(Blocks.SOUL_LANTERN));
        }
        criegula(l, c);
        // the Management Branch's office, north of the square: its clerk behind the counter
        BlockPos o = c.offset(0, 0, -9);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-4, 1, -4), o.offset(4, 5, 2))) {
            boolean wall = Math.abs(p.getX() - o.getX()) == 4 || p.getZ() == o.getZ() - 4 || p.getZ() == o.getZ() + 2;
            set(l, p, p.getY() == o.getY() + 5 ? b(Blocks.DEEPSLATE_TILES) : wall ? b(Blocks.POLISHED_DEEPSLATE) : b(Blocks.AIR));
        }
        for (int x = -4; x <= 4; x += 2) set(l, o.offset(x, 6, -4), b(Blocks.POLISHED_DEEPSLATE));   // a parapet
        box(l, o.offset(-1, 1, 2), o.offset(1, 3, 2), b(Blocks.AIR));
        box(l, o.offset(-2, 1, 0), o.offset(2, 1, 0), b(Blocks.DARK_OAK_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP));
        box(l, o.offset(-3, 1, -3), o.offset(3, 3, -3), b(Blocks.BOOKSHELF));
        set(l, o.offset(0, 4, -1), b(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        for (int x : new int[]{-3, 3}) box(l, o.offset(x, 2, 2), o.offset(x, 3, 2), b(Blocks.GLASS));
        clerk(l, c.offset(0, 1, -10));
    }

    /** A miner's house at h, its door facing `front`: stone below, timber above, a balcony, a gabled roof. */
    private static void house(ServerLevel l, BlockPos h, Direction front, BlockState stone) {
        Direction side = front.getClockWise();
        for (int f = -2; f <= 2; f++)
            for (int s = -2; s <= 2; s++)
                for (int y = 0; y <= 6; y++) {
                    BlockPos p = h.relative(front, f).relative(side, s).above(y);
                    boolean wall = Math.abs(f) == 2 || Math.abs(s) == 2;
                    boolean corner = Math.abs(f) == 2 && Math.abs(s) == 2;
                    BlockState st = y == 3 ? b(Blocks.SPRUCE_PLANKS)
                            : !wall ? b(Blocks.AIR)
                            : y < 3 ? stone
                            : corner ? b(Blocks.STRIPPED_SPRUCE_LOG) : b(Blocks.CALCITE);
                    set(l, p, st);
                }
        // windows, the door, a balcony on the upper floor's front
        for (int s : new int[]{-1, 1}) {
            set(l, h.relative(front, 2).relative(side, s).above(1), b(Blocks.GLASS_PANE));
            set(l, h.relative(front, 2).relative(side, s).above(5), b(Blocks.GLASS_PANE));
            set(l, h.relative(front, -2).relative(side, s).above(5), b(Blocks.GLASS_PANE));
        }
        set(l, h.relative(front, 2), b(Blocks.AIR));
        set(l, h.relative(front, 2).above(), b(Blocks.AIR));
        for (int s = -2; s <= 2; s++) {
            set(l, h.relative(front, 3).relative(side, s).above(3), b(Blocks.SPRUCE_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                    net.minecraft.world.level.block.state.properties.SlabType.TOP));
            set(l, h.relative(front, 3).relative(side, s).above(4), b(Blocks.SPRUCE_FENCE));
        }
        set(l, h.relative(front, 2).above(4), b(Blocks.AIR));
        set(l, h.relative(front, 2).above(5), b(Blocks.AIR));
        // the gabled roof, its ridge running front to back; the gable ends and the eaves walled up to it
        for (int f = -2; f <= 2; f++)
            for (int s = -2; s <= 2; s++) {
                int top = 7 + 2 - Math.abs(s);
                for (int y = 7; y < top; y++)
                    if (Math.abs(f) == 2 || Math.abs(s) == 2) set(l, h.relative(front, f).relative(side, s).above(y), b(Blocks.CALCITE));
                if (Math.abs(s) == 2) set(l, h.relative(front, f).relative(side, s).above(7), b(Blocks.CALCITE));
            }
        for (int s = -3; s <= 3; s++)
            for (int f = -3; f <= 3; f++) {
                BlockPos p = h.relative(front, f).relative(side, s).above(7 + 3 - Math.abs(s));
                set(l, p, s == 0 ? b(Blocks.DEEPSLATE_TILES) : stair(Blocks.DEEPSLATE_TILE_STAIRS, s < 0 ? side : side.getOpposite()));
            }
        set(l, h.above(2), b(Blocks.LANTERN));
        set(l, h.relative(front, -1).relative(side, -1).above(4), b(Blocks.BARREL));
    }

    /** Criegula: a hall of many magi's workshops, open between its piers, chimneys up into the dark. */
    private static void criegula(ServerLevel l, BlockPos c) {
        BlockState pier = b(Blocks.POLISHED_DEEPSLATE), roof = b(Blocks.DEEPSLATE_TILES);
        for (int x = -6; x <= 6; x += 4)
            for (int z = -6; z <= 6; z += 4)
                if (Math.abs(x) == 6 || Math.abs(z) == 6) box(l, c.offset(x, 1, z), c.offset(x, 6, z), pier);
        box(l, c.offset(-7, 7, -7), c.offset(7, 7, 7), roof);
        box(l, c.offset(-6, 8, -6), c.offset(6, 8, 6), b(Blocks.POLISHED_DEEPSLATE_SLAB));
        for (int[] ch : new int[][]{{-4, -4}, {4, 4}, {-4, 4}}) box(l, c.offset(ch[0], 8, ch[1]), c.offset(ch[0], 13, ch[1]), b(Blocks.BRICKS));
        box(l, c.offset(-6, 0, -6), c.offset(6, 0, 6), b(Blocks.POLISHED_DEEPSLATE));
        // the workshops round the hall, each its own magus's: alchemy, smithing, gems, scribes, smelting
        set(l, c.offset(0, 1, 0), ModBlocks.MAGECRAFT_TABLE.get().defaultBlockState());
        BlockState[] benches = {b(Blocks.BREWING_STAND), b(Blocks.CAULDRON), b(Blocks.ANVIL), b(Blocks.SMITHING_TABLE),
                b(Blocks.STONECUTTER), b(Blocks.BLAST_FURNACE), b(Blocks.LECTERN), b(Blocks.CRAFTING_TABLE),
                b(Blocks.GRINDSTONE), b(Blocks.FLETCHING_TABLE), b(Blocks.LOOM), b(Blocks.CARTOGRAPHY_TABLE)};
        int k = 0;
        for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != 4 || (Math.abs(x) + Math.abs(z)) % 3 != 0) continue;
                set(l, c.offset(x, 1, z), benches[k++ % benches.length]);
            }
        for (int[] lamp : new int[][]{{-3, -3}, {3, 3}, {-3, 3}, {3, -3}, {0, 0}})
            set(l, c.offset(lamp[0], 6, lamp[1]), b(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
    }

    /**
     * The Ancient Heart: the dragon's heart, dug out and made a sacrificial hearth, on a stepped
     * hearth in a dome whose Bounded Fields no battle can mark; arteries run from it into the walls.
     */
    private static void buildHeart(ServerLevel l, BlockPos c) {
        cavern(l, c.above(3), 11, 7, 11, b(Blocks.REINFORCED_DEEPSLATE));
        box(l, c.offset(-11, -1, -11), c.offset(11, -1, 11), b(Blocks.REINFORCED_DEEPSLATE));
        // a band of runes round the dome (the Bounded Field), braziers at the quarters
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-11, 4, -11), c.offset(11, 4, 11))) {
            double r = Math.sqrt(p.distSqr(new BlockPos(c.getX(), p.getY(), c.getZ())));
            if (r > 9.6 && r < 10.6 && l.getBlockState(p).isAir()) set(l, p, b(Blocks.CHISELED_POLISHED_BLACKSTONE));
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos br = c.relative(d, 8);
            box(l, br, br.above(), b(Blocks.POLISHED_BLACKSTONE_WALL));
            set(l, br.above(2), b(Blocks.SOUL_CAMPFIRE));
        }
        // the stepped hearth, a ring of magma, campfires at its foot
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-5, 0, -5), c.offset(5, 0, 5))) {
            double r = Math.sqrt(p.distSqr(c));
            if (r <= 5.5) set(l, p, r > 3.5 ? b(Blocks.POLISHED_BLACKSTONE_BRICKS) : r > 2.5 ? b(Blocks.MAGMA_BLOCK) : b(Blocks.POLISHED_BLACKSTONE));
        }
        for (Direction d : Direction.Plane.HORIZONTAL) set(l, c.relative(d, 5).above(), b(Blocks.CAMPFIRE));
        // the heart: a great red mass round its glowing core, veined, its arteries running into the walls
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-3, 1, -3), c.offset(3, 6, 3))) {
            double dx = p.getX() - c.getX(), dy = (p.getY() - c.getY() - 3) * 0.9, dz = p.getZ() - c.getZ();
            double d = dx * dx + dy * dy + dz * dz;
            if (d <= 7.5) set(l, p, worn(p, 4) ? b(Blocks.CRYING_OBSIDIAN) : b(Blocks.NETHER_WART_BLOCK));
        }
        set(l, c.above(3), b(Blocks.SHROOMLIGHT));
        for (Direction d : Direction.Plane.HORIZONTAL)
            for (int r = 3; r <= 10; r++) {
                int y = 4 + (r - 3) / 3;
                set(l, c.relative(d, r).above(y), b(Blocks.NETHER_WART_BLOCK));
                if (r % 3 == 0) set(l, c.relative(d, r).above(y + 1), b(Blocks.CRIMSON_HYPHAE));
            }
    }

    /**
     * The Carillon Observatory, inside the dragon's severed head: a vault of bone set with points of
     * light, fangs along the jaw, the two eyes still alight; where Sealing Designations are decided,
     * a ring of seats round the council table under the great bell.
     */
    private static void buildObservatory(ServerLevel l, BlockPos c) {
        BlockState bone = ModBlocks.DRAGON_BONE.get().defaultBlockState();
        cavern(l, c.above(5), 14, 9, 14, bone);
        box(l, c.offset(-14, -1, -14), c.offset(14, -1, 14), b(Blocks.POLISHED_DEEPSLATE));
        // points of light in the vault, like stars
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-15, 6, -15), c.offset(15, 15, 15)))
            if (l.getBlockState(p).is(bone.getBlock()) && worn(p, 23) && l.getBlockState(p.below()).isAir()) set(l, p, b(Blocks.PEARLESCENT_FROGLIGHT));
        // the eyes, alight, each with a slit of a pupil
        for (int side : new int[]{-1, 1}) {
            box(l, c.offset(side * 7 - 1, 7, 12), c.offset(side * 7 + 1, 9, 14), b(Blocks.OCHRE_FROGLIGHT));
            box(l, c.offset(side * 7, 7, 12), c.offset(side * 7, 9, 12), b(Blocks.POLISHED_BLACKSTONE));
        }
        // the fangs along the jaw, above and below
        for (int x = -9; x <= 9; x += 2) {
            box(l, c.offset(x, 0, 11), c.offset(x, (x % 4 == 1 || x % 4 == -3) ? 2 : 1, 11), bone);
            set(l, c.offset(x + 1, 11, 11), bone);
            set(l, c.offset(x + 1, 10, 11), bone);
        }
        set(l, c.above(9), bone);
        set(l, c.above(8), b(Blocks.BELL).setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
        // the council: a round table, two tiers of seats round it facing in
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-3, 0, -3), c.offset(3, 0, 3)))
            if (p.distSqr(c) <= 6) set(l, p, b(Blocks.POLISHED_DEEPSLATE_SLAB));
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            for (int tier = 0; tier < 2; tier++) {
                double r = 6 + tier * 2;
                BlockPos s = c.offset((int) Math.round(Math.cos(a) * r), tier, (int) Math.round(Math.sin(a) * r));
                if (s.getZ() - c.getZ() >= 4 && Math.abs(s.getX() - c.getX()) <= 2) continue;   // the way to the clerk's desk
                if (tier == 1) set(l, s.below(), b(Blocks.POLISHED_DEEPSLATE));
                Direction toCentre = Direction.getApproximateNearest(c.getX() - s.getX(), 0, c.getZ() - s.getZ());
                set(l, s, stair(Blocks.DARK_OAK_STAIRS, toCentre.getOpposite()));
            }
        }
        box(l, c.offset(-1, 0, 4), c.offset(1, 0, 4), b(Blocks.DARK_OAK_SLAB));
        clerk(l, c.offset(0, 0, 5));
        for (int[] lamp : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) {
            box(l, c.offset(lamp[0], 0, lamp[1]), c.offset(lamp[0], 1, lamp[1]), b(Blocks.POLISHED_BLACKSTONE_WALL));
            set(l, c.offset(lamp[0], 2, lamp[1]), b(Blocks.SOUL_LANTERN));
        }
    }

    /**
     * A ladder shaft from Magisfair's floor, through the Heart, down to the Observatory. Between the
     * places it runs through Od Vena, "Britain's Leyline cavern", its walls veined with the glowing
     * green Magic Circuits fused into the earth.
     */
    private static void buildShaft(ServerLevel l, BlockPos o) {
        int x = o.getX() + 10, z = o.getZ();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        BlockState rock = b(Blocks.DEEPSLATE), vein = b(Blocks.VERDANT_FROGLIGHT);
        for (int y = o.getY() + MAGISFAIR.getY(); y >= o.getY() + OBSERVATORY.getY(); y--) {
            BlockPos p = new BlockPos(x, y, z);
            int ry = y - o.getY();   // inside the Heart or the Observatory the ladder stands in the open; elsewhere the corridor seals off the caves
            boolean open = ((ry >= HEART.getY() - 1 && ry <= HEART.getY() + 10) || (ry >= OBSERVATORY.getY() - 1 && ry <= OBSERVATORY.getY() + 14))
                    && l.getBlockState(p.west(2)).isAir() && l.getBlockState(p.west(3)).isAir();
            // the corridor: two blocks of air west of the ladder, walled in rock threaded with veins
            for (int dx = -3; dx <= 1 && !open; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos q = new BlockPos(x + dx, y, z + dz);
                    boolean wall = dx == -3 || dx == 1 || Math.abs(dz) == 2;
                    if (!wall) {
                        set(l, q, b(Blocks.AIR));   // all of the inside, the ladder's column too (the ladder goes in after)
                        continue;
                    }
                    int around = Math.floorMod(dx * 3 + dz * 7 + y, 9);
                    if (l.getBlockState(q).is(Blocks.REINFORCED_DEEPSLATE) || l.getBlockState(q).is(ModBlocks.DRAGON_BONE.get())) continue;
                    set(l, q, around == 0 || (y % 7 == 0 && worn(q, 2)) ? vein : rock);
                }
            set(l, p.east(), b(Blocks.DEEPSLATE_BRICKS));
            set(l, p, ladder);
        }
    }

    /**
     * Od Vena as a labyrinth (TYPE-MOON wiki, "Spiritual Tomb of Albion": the Great Magic Circuit,
     * "Britain's Leyline cavern"): corridors three wide and three high leading off the shaft between
     * Magisfair and the Heart, their walls the leyline's rock threaded with glowing green circuits and
     * now and then a bone of the dragon, amethyst grown in some dead ends. The whole block, walls,
     * floor and ceiling, is solid rock round the corridors, so the cave world's water stays out.
     * Gap-fills: all of it (canon gives Od Vena no plan); one maze, the same in every world.
     */
    public static void buildLabyrinth(ServerLevel l, BlockPos o) {
        BlockPos c = o.offset(LABYRINTH);
        BlockState rock = b(Blocks.DEEPSLATE), vein = b(Blocks.VERDANT_FROGLIGHT), bone = ModBlocks.DRAGON_BONE.get().defaultBlockState();
        // the solid block, every corridor then cut out of it
        for (BlockPos q : BlockPos.betweenClosed(c, c.offset(SPAN - 1, CELL, SPAN - 1))) {
            boolean lit = worn(q, 11) || (q.getY() == c.getY() + 2 && worn(q, 4));
            set(l, q, lit ? vein : worn(q, 37) ? bone : rock);
        }
        boolean[][] seen = new boolean[CELLS][CELLS];
        java.util.Deque<int[]> path = new java.util.ArrayDeque<>();
        java.util.Random random = new java.util.Random(0xA1B10L);
        seen[4][0] = true;   // from the cell by the shaft
        path.push(new int[]{4, 0});
        carve(l, c, 4, 0, -1, -1);
        java.util.List<int[]> deadEnds = new java.util.ArrayList<>();
        while (!path.isEmpty()) {
            int[] at = path.peek();
            java.util.List<int[]> next = new java.util.ArrayList<>();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int i = at[0] + d[0], j = at[1] + d[1];
                if (i >= 0 && j >= 0 && i < CELLS && j < CELLS && !seen[i][j]) next.add(new int[]{i, j});
            }
            if (next.isEmpty()) {
                int[] done = path.pop();
                long open = java.util.stream.Stream.of(new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                        .filter(d -> l.getBlockState(c.offset(cx(done[0]) + 1 + d[0] * 2, 1, cx(done[1]) + 1 + d[1] * 2)).isAir()).count();
                if (open == 1) deadEnds.add(done);
                continue;
            }
            int[] to = next.get(random.nextInt(next.size()));
            seen[to[0]][to[1]] = true;
            carve(l, c, to[0], to[1], at[0], at[1]);
            path.push(to);
        }
        for (int k = 0; k < deadEnds.size(); k += 3) {   // amethyst grown in every third dead end
            int[] d = deadEnds.get(k);
            set(l, c.offset(cx(d[0]) + 1, 1, cx(d[1]) + 1), b(Blocks.AMETHYST_CLUSTER));
        }
        // the way in: a landing off the shaft and a door through to the first cell
        BlockPos m = o.offset(LABYRINTH_MARK);
        set(l, m, b(Blocks.CHISELED_DEEPSLATE));
        set(l, m.south(), b(Blocks.DEEPSLATE_BRICKS));
        set(l, m.west(), b(Blocks.DEEPSLATE_BRICKS));
        set(l, m.west().south(), b(Blocks.DEEPSLATE_BRICKS));
        for (int z = 2; z <= 3; z++)
            for (int x = 8; x <= 9; x++) {
                set(l, o.offset(x, LABYRINTH.getY(), z), b(Blocks.DEEPSLATE_BRICKS));
                for (int y = 1; y <= 3; y++) set(l, o.offset(x, LABYRINTH.getY() + y, z), b(Blocks.AIR));
            }
    }

    /** A cell's first inside block from the labyrinth's corner (cells are three wide, one wall between). */
    private static int cx(int i) {
        return 1 + i * CELL;
    }

    /** Cuts cell (i, j) out, and the wall between it and (pi, pj) if that is a neighbour. */
    private static void carve(ServerLevel l, BlockPos c, int i, int j, int pi, int pj) {
        int x0 = cx(i), z0 = cx(j);
        if (pi >= 0) {   // the cut spans both cells and the wall between
            x0 = Math.min(x0, cx(pi));
            z0 = Math.min(z0, cx(pj));
        }
        int x1 = Math.max(cx(i), pi >= 0 ? cx(pi) : cx(i)) + CELL - 2, z1 = Math.max(cx(j), pj >= 0 ? cx(pj) : cx(j)) + CELL - 2;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(x0, 1, z0), c.offset(x1, CELL - 1, z1))) set(l, q, b(Blocks.AIR));
    }
}
