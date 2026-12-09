package com.fatemagecraft.magic.second;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magic.MagicService;
import com.fatemagecraft.magic.TrueMagic;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * The Second Magic's own workings for its Magician (TYPE-MOON wiki, "Second Magic"):
 * <ul>
 *   <li><b>Parallel World Transfer.</b> "To travel between Parallel Worlds, Zelretch transfers himself to
 *       jewels in a different temporal axis": enough jewels gathered there to take his shape, his soul
 *       moved into them, and his body left behind "will turn back into a pile of jewels". He arrives in
 *       the same place in the other world. Here the overworld and a mirror world (the same land, where
 *       nothing anyone built has happened) answer each other, and each crossing costs
 *       {@value #JEWELS} cut gems.</li>
 *   <li><b>Observation Room.</b> A spherical room "said to be a 'completed world'", "jet black in
 *       appearance, dotted with points of light resembling stars", with a wooden chair floating at its
 *       centre. It is "hard to enter". The Magician goes there and back.</li>
 * </ul>
 * Gap-fills: the mirror world being one world, untouched; the jewel count; the room's size and its
 * star blocks. Left out: the hovering book, the tiny time travel of each crossing, observing and
 * rewriting other worlds' outcomes.
 */
public final class Kaleidoscope {
    private Kaleidoscope() {}

    public static final ResourceKey<Level> MIRROR = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "mirror_world"));
    public static final ResourceKey<Level> ROOM = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "observation_room"));
    public static final int JEWELS = 8;
    public static final BlockPos CENTRE = new BlockPos(0, 32, 0);
    public static final int RADIUS = 10;

    private static void fail(ServerPlayer p, String key) {
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft." + key).withStyle(ChatFormatting.GRAY));
    }

    private static int jewels(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : p.getInventory()) if (ModItems.GEMS.stream().anyMatch(g -> s.is(g.get()))) n += s.getCount();
        return n;
    }

    private static void spendJewels(ServerPlayer p) {
        int left = JEWELS;
        for (ItemStack s : p.getInventory()) {
            if (left == 0) break;
            if (ModItems.GEMS.stream().noneMatch(g -> s.is(g.get()))) continue;
            int take = Math.min(left, s.getCount());
            s.shrink(take);
            left -= take;
        }
    }

    /** Crosses between the overworld and the mirror world, to the same place. Public for tests. */
    public static boolean transfer(ServerPlayer p) {
        var server = p.level().getServer();
        ResourceKey<Level> here = p.level().dimension();
        ResourceKey<Level> there = here == Level.OVERWORLD ? MIRROR : here == MIRROR ? Level.OVERWORLD : null;
        if (there == null) { fail(p, "kaleidoscope_no_parallel"); return false; }
        if (MagicService.magicOf(p).filter(m -> m == TrueMagic.SECOND).isEmpty()) { fail(p, "magic_not_yours"); return false; }
        if (jewels(p) < JEWELS) { fail(p, "kaleidoscope_jewels"); return false; }
        ServerLevel to = server.getLevel(there);
        if (to == null) { fail(p, "kaleidoscope_no_parallel"); return false; }
        if (!MagicService.use(p, TrueMagic.SECOND, null)) return false;
        spendJewels(p);
        // The body left behind turns back into jewels.
        MagicFx.shards(p.level(), p.position().add(0, 1, 0), 40, 0.3, TrueMagic.SECOND.color);
        p.level().playSound(null, p, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.2f, 0.8f);
        to.getChunk(p.getBlockX() >> 4, p.getBlockZ() >> 4);   // generate the landing chunk first, or its height reads as the bottom
        int y = to.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ());
        Vec3 at = new Vec3(p.getX(), Math.max(y, to.getMinY() + 1), p.getZ());
        p.teleport(new TeleportTransition(to, at, Vec3.ZERO, p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
        MagicFx.glyphs(to, at.add(0, 1, 0), 30, 0.6, TrueMagic.SECOND.color);
        to.playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.2f);
        return true;
    }

    /** Goes to the Observation Room, or back from it to where the Magician left. Public for tests. */
    public static boolean observe(ServerPlayer p) {
        var server = p.level().getServer();
        if (p.level().dimension() == ROOM) {
            GlobalPos back = p.getData(ModAttachments.KALEIDO_RETURN)
                    .orElse(GlobalPos.of(Level.OVERWORLD, server.overworld().getRespawnData().pos()));
            ServerLevel to = server.getLevel(back.dimension());
            if (to == null) to = server.overworld();
            p.setData(ModAttachments.KALEIDO_RETURN, Optional.empty());
            p.teleport(new TeleportTransition(to, Vec3.atBottomCenterOf(back.pos()), Vec3.ZERO, p.getYRot(), 0, TeleportTransition.DO_NOTHING));
            return true;
        }
        if (MagicService.magicOf(p).filter(m -> m == TrueMagic.SECOND).isEmpty()) { fail(p, "magic_not_yours"); return false; }
        ServerLevel room = server.getLevel(ROOM);
        if (room == null) { fail(p, "kaleidoscope_no_parallel"); return false; }
        if (!MagicService.use(p, TrueMagic.SECOND, null)) return false;
        build(room, CENTRE);
        p.setData(ModAttachments.KALEIDO_RETURN, Optional.of(GlobalPos.of(p.level().dimension(), p.blockPosition())));
        Vec3 seat = Vec3.atBottomCenterOf(CENTRE.above());
        p.teleport(new TeleportTransition(room, seat, Vec3.ZERO, p.getYRot(), 0, TeleportTransition.DO_NOTHING));
        MagicFx.motes(room, Vec3.atCenterOf(CENTRE), 200, RADIUS * 0.6, 0.01, 0xFFFFFF);
        return true;
    }

    /** The jet-black sphere with its stars and the floating chair, built once. Public for tests. */
    public static void build(ServerLevel room, BlockPos centre) {
        if (room.getBlockState(centre).getBlock() == Blocks.DARK_OAK_STAIRS) return;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-RADIUS, -RADIUS, -RADIUS), centre.offset(RADIUS, RADIUS, RADIUS))) {
            double d = Math.sqrt(pos.distSqr(centre));
            if (d > RADIUS || d <= RADIUS - 1) continue;
            // About one shell block in twenty-five is a point of light.
            boolean star = Math.floorMod(pos.hashCode() * 31 + pos.getY() * 7, 25) == 0;
            room.setBlock(pos, star ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.CONCRETE.black().defaultBlockState(), 2);
        }
        room.setBlock(centre, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 2);
    }

    /** Parallel World Transfer, a craft only the Second's Magician can work. */
    public static final class Transfer extends SignatureCraft {
        public Transfer() { super(null, null, 10f, 10f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) { transfer(caster); }
    }

    /** The Observation Room, a craft only the Second's Magician can work. */
    public static final class Observe extends SignatureCraft {
        public Observe() { super(null, null, 10f, 10f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) { observe(caster); }
    }
}
