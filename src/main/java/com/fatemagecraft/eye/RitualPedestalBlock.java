package com.fatemagecraft.eye;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A Ritual Pedestal: four of them ring a Ritual Circle two blocks out, each holding a reagent, for
 * the Mystic Eye attunement and Spiritual Surgery (see {@link EyeRitual}). Use with an item to set
 * one down; use empty-handed to take it back.
 */
public class RitualPedestalBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 2, 13), Block.box(5, 2, 5, 11, 11, 11),
            Block.box(3.5, 11, 3.5, 12.5, 13, 12.5));

    public RitualPedestalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RitualPedestalBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof RitualPedestalBlockEntity be) || !be.item().isEmpty())
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide()) {
            ItemStack laid = stack.copyWithCount(1);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.fatemagecraft.mysticcode.FragarachItem.laid(sp, laid);
            be.setItem(laid);
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof RitualPedestalBlockEntity be) || be.item().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            ItemStack out = level instanceof net.minecraft.server.level.ServerLevel sl
                    ? com.fatemagecraft.mysticcode.FragarachItem.takenUp(sl, pos, be.item()) : be.item();
            player.getInventory().placeItemBackInInventory(out, net.minecraft.util.Prediction.SERVER_ONLY);
            be.setItem(ItemStack.EMPTY);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.8f, 1f);
        }
        return InteractionResult.SUCCESS;
    }

    // The held item is dropped by RitualPedestalBlockEntity.preRemoveSideEffects, which runs however the block goes.
}
