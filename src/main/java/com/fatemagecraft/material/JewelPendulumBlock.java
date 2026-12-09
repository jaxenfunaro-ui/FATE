package com.fatemagecraft.material;

import com.fatemagecraft.registry.ModParticles;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Tohsaka Jewel Pendulum. TYPE-MOON wiki (Tohsaka residence): an heirloom jewel bob with ink
 * running down its string, used "like a fax". Two pendulums are linked by sneak-using one and then
 * the other with an empty hand; a written book used on one is written out at the other, where
 * anyone can take it. [gap-fill: the linking, the book as the message, the reach across dimensions]
 */
public class JewelPendulumBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 15, 13);
    /** Who is linking, and the first pendulum they touched. */
    private static final Map<UUID, GlobalPos> LINKING = new HashMap<>();

    public JewelPendulumBlock(Properties p) { super(p); }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new JewelPendulumBlockEntity(pos, state); }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.WRITTEN_BOOK)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) send(sl, pos, stack, sp);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) link(sl, pos, sp);
        else if (level.getBlockEntity(pos) instanceof JewelPendulumBlockEntity be && !be.letter().isEmpty()) {
            player.getInventory().placeItemBackInInventory(be.letter(), net.minecraft.util.Prediction.SERVER_ONLY);
            be.setLetter(ItemStack.EMPTY);
        } else return InteractionResult.PASS;
        return InteractionResult.SUCCESS;
    }

    /** First touch remembers this pendulum; the second, on another pendulum, ties the two together. */
    public static void link(ServerLevel level, BlockPos pos, ServerPlayer p) {
        GlobalPos here = GlobalPos.of(level.dimension(), pos);
        GlobalPos first = LINKING.remove(p.getUUID());
        if (first == null || first.equals(here) || !(at(level, first) instanceof JewelPendulumBlockEntity other)
                || !(level.getBlockEntity(pos) instanceof JewelPendulumBlockEntity be)) {
            LINKING.put(p.getUUID(), here);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendulum_first").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        be.setPartner(Optional.of(first));
        other.setPartner(Optional.of(here));
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1f, 1.2f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendulum_linked").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** Writes the book out at the partner pendulum; the sender keeps their copy. */
    public static boolean send(ServerLevel level, BlockPos pos, ItemStack book, ServerPlayer p) {
        if (!(level.getBlockEntity(pos) instanceof JewelPendulumBlockEntity be)) return false;
        JewelPendulumBlockEntity other = be.partner().map(g -> at(level, g)).orElse(null) instanceof JewelPendulumBlockEntity o ? o : null;
        if (other == null) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendulum_unlinked").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!other.letter().isEmpty()) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendulum_full").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        other.setLetter(book.copyWithCount(1));
        for (var end : new BlockEntity[]{be, other})
            if (end.getLevel() instanceof ServerLevel l) {
                Vec3 bob = Vec3.atCenterOf(end.getBlockPos()).add(0.25, -0.1, 0);
                MagicFx.puff(l, ModParticles.INK_DROP.get(), bob, 8, 0.05, 0.02);
                l.playSound(null, end.getBlockPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
            }
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendulum_sent").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    /** The pendulum at a position, if its chunk is loaded. */
    private static @Nullable BlockEntity at(ServerLevel any, GlobalPos g) {
        ServerLevel l = any.getServer().getLevel(g.dimension());
        return l != null && l.isLoaded(g.pos()) ? l.getBlockEntity(g.pos()) : null;
    }
}
