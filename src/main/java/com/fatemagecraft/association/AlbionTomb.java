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
        if (tomb.getData(ModAttachments.ALBION_BUILT)) return;
        build(tomb, BlockPos.ZERO);
        tomb.setData(ModAttachments.ALBION_BUILT, true);
    }

    /** Builds the three places and the shaft, offset by `o` (the origin in Albion itself). */
    public static void build(ServerLevel l, BlockPos o) {
        buildMagisfair(l, o.offset(MAGISFAIR));
        buildHeart(l, o.offset(HEART));
        buildObservatory(l, o.offset(OBSERVATORY));
        buildShaft(l, o);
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

    /** Magisfair: a great hall in the rock, miners' houses round the Composite Workshop Criegula. */
    private static void buildMagisfair(ServerLevel l, BlockPos c) {
        cavern(l, c.above(4), 24, 10, 24, null);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-22, -1, -22), c.offset(22, 0, 22)))
            if (p.distSqr(new BlockPos(c.getX(), p.getY(), c.getZ())) <= 22 * 22) set(l, p, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        BlockState brick = Blocks.STONE_BRICKS.defaultBlockState(), roof = Blocks.DEEPSLATE_TILES.defaultBlockState();
        for (int i = 0; i < 8; i++) {                       // eight miners' houses round the square
            double a = Math.PI * 2 * i / 8;
            BlockPos h = c.offset((int) Math.round(Math.cos(a) * 15), 1, (int) Math.round(Math.sin(a) * 15));
            for (BlockPos p : BlockPos.betweenClosed(h.offset(-2, 0, -2), h.offset(2, 3, 2))) {
                boolean wall = Math.abs(p.getX() - h.getX()) == 2 || Math.abs(p.getZ() - h.getZ()) == 2;
                set(l, p, p.getY() == h.getY() + 3 ? roof : wall ? brick : Blocks.AIR.defaultBlockState());
            }
            Direction toCentre = Direction.getApproximateNearest(c.getX() - h.getX(), 0, c.getZ() - h.getZ());
            BlockPos door = h.relative(toCentre, 2);
            set(l, door, Blocks.AIR.defaultBlockState());
            set(l, door.above(), Blocks.AIR.defaultBlockState());
            set(l, h.above(2), Blocks.LANTERN.defaultBlockState());
        }
        // Criegula: workshops of many magi under one roof, open on all sides
        for (int x = -4; x <= 4; x += 8)
            for (int z = -4; z <= 4; z += 8) box(l, c.offset(x, 1, z), c.offset(x, 5, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        box(l, c.offset(-4, 6, -4), c.offset(4, 6, 4), roof);
        set(l, c.offset(0, 1, 0), ModBlocks.MAGECRAFT_TABLE.get().defaultBlockState());
        set(l, c.offset(-2, 1, -2), Blocks.CRAFTING_TABLE.defaultBlockState());
        set(l, c.offset(2, 1, -2), Blocks.ANVIL.defaultBlockState());
        set(l, c.offset(-2, 1, 2), Blocks.SMITHING_TABLE.defaultBlockState());
        set(l, c.offset(2, 1, 2), Blocks.BLAST_FURNACE.defaultBlockState());
        set(l, c.offset(0, 1, 3), Blocks.STONECUTTER.defaultBlockState());
        set(l, c.offset(0, 5, 0), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        for (int i = 0; i < 12; i++) {                      // lights along the hall
            double a = Math.PI * 2 * i / 12;
            set(l, c.offset((int) Math.round(Math.cos(a) * 20), 1, (int) Math.round(Math.sin(a) * 21)), Blocks.SOUL_LANTERN.defaultBlockState());
        }
        clerk(l, c.offset(0, 1, -8));                         // the Management Branch's desk
        box(l, c.offset(-1, 1, -9), c.offset(1, 1, -9), Blocks.DARK_OAK_SLAB.defaultBlockState());
    }

    /** The Ancient Heart: the dragon's heart made a hearth, in walls no battle can mark. */
    private static void buildHeart(ServerLevel l, BlockPos c) {
        cavern(l, c.above(3), 11, 7, 11, Blocks.REINFORCED_DEEPSLATE.defaultBlockState());
        box(l, c.offset(-11, -1, -11), c.offset(11, -1, 11), Blocks.REINFORCED_DEEPSLATE.defaultBlockState());
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-3, 0, -3), c.offset(3, 0, 3)))
            if (p.distManhattan(c) >= 3) set(l, p, Blocks.MAGMA_BLOCK.defaultBlockState());
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, 1, -2), c.offset(2, 5, 2)))
            if (p.distSqr(c.above(3)) <= 5) set(l, p, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        set(l, c.above(3), Blocks.SHROOMLIGHT.defaultBlockState());
        for (Direction d : Direction.Plane.HORIZONTAL) set(l, c.relative(d, 5), Blocks.CAMPFIRE.defaultBlockState());
    }

    /** The Carillon Observatory: the dragon's head in bone, its two eyes still alight, the great bell. */
    private static void buildObservatory(ServerLevel l, BlockPos c) {
        cavern(l, c.above(5), 14, 9, 14, com.fatemagecraft.registry.ModBlocks.DRAGON_BONE.get().defaultBlockState());
        box(l, c.offset(-14, -1, -14), c.offset(14, -1, 14), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        for (int side : new int[]{-1, 1})
            box(l, c.offset(side * 7 - 1, 7, 12), c.offset(side * 7 + 1, 9, 14), Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        set(l, c.above(9), com.fatemagecraft.registry.ModBlocks.DRAGON_BONE.get().defaultBlockState());
        set(l, c.above(8), Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
        box(l, c.offset(-1, 0, 4), c.offset(1, 0, 4), Blocks.DARK_OAK_SLAB.defaultBlockState());
        clerk(l, c.offset(0, 0, 5));
    }

    /** A ladder shaft from Magisfair's floor, through the Heart, down to the Observatory. */
    private static void buildShaft(ServerLevel l, BlockPos o) {
        int x = o.getX() + 10, z = o.getZ();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        for (int y = o.getY() + MAGISFAIR.getY(); y >= o.getY() + OBSERVATORY.getY(); y--) {
            BlockPos p = new BlockPos(x, y, z);
            set(l, p.east(), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            set(l, p, ladder);
        }
    }
}
