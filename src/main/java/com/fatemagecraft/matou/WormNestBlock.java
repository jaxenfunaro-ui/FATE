package com.fatemagecraft.matou;

import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A Worm Jar or the worm pit (see {@link WormNestBlockEntity}). Use with a Crest Worm to put it in,
 * with a feed to feed them; use empty-handed to take out the brood, or a worm when there is none.
 */
public class WormNestBlock extends BaseEntityBlock {
    private static final VoxelShape JAR = Block.box(4, 0, 4, 12, 12, 12);
    final boolean pit;

    public WormNestBlock(boolean pit, Properties properties) {
        super(properties);
        this.pit = pit;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return pit ? Shapes.block() : JAR;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WormNestBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.WORM_NEST.get(), WormNestBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof WormNestBlockEntity be)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        boolean took = stack.is(ModItems.CREST_WORM.get()) ? be.addWorm() : be.setFeed(stack);
        if (!took) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide()) {
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.7f, 0.8f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WormNestBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ItemStack out = !be.output().isEmpty() ? be.takeOutput() : be.takeWorm() ? new ItemStack(ModItems.CREST_WORM.get()) : ItemStack.EMPTY;
        if (out.isEmpty()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp)
                sp.sendSystemMessage(Component.translatable("message.fatemagecraft.worm_nest", be.worms(), be.capacity()), true);
            return InteractionResult.SUCCESS;
        }
        player.getInventory().placeItemBackInInventory(out, net.minecraft.util.Prediction.SERVER_ONLY);
        level.playSound(null, pos, SoundEvents.SILVERFISH_STEP, SoundSource.BLOCKS, 0.8f, 0.8f);
        return InteractionResult.SUCCESS;
    }
}
