package com.fatemagecraft.matou;

import com.fatemagecraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The main-body worm, hidden where its owner sets it down (see {@link WormBody}). Its owner can take
 * it up again by crouching and using it empty-handed; broken any other way it dies, and they with it.
 */
public class SoulWormBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 3, 11);

    public SoulWormBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SoulWormBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer p && WormBody.state(p).active() && WormBody.state(p).soul().isEmpty()
                && level.getBlockEntity(pos) instanceof SoulWormBlockEntity be) {
            be.setOwner(p.getUUID());
            WormBody.hideSoul(p, GlobalPos.of(level.dimension(), pos));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || !player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof SoulWormBlockEntity be)
                || !p.getUUID().equals(be.owner())) return InteractionResult.PASS;
        WormBody.takeSoul(p);
        level.removeBlock(pos, false);
        p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.SOUL_WORM.get()), net.minecraft.util.Prediction.SERVER_ONLY);
        return InteractionResult.SUCCESS_SERVER;
    }
}
