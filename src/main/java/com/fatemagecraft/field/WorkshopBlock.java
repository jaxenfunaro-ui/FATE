package com.fatemagecraft.field;

import com.fatemagecraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Workshop core: placing it claims a Workshop for the placer; use it to see its status, sneak-use
 * another's to seize it, sneak-use one's own to make it a wilderness Workshop (or back).
 */
public class WorkshopBlock extends BaseEntityBlock {
    /** The low dais under the sealing circle; matches the Blockbench model (tools/blockbench/workshop_core.bbmodel). */
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);   // the dais under the sealing circle

    public WorkshopBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WorkshopBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.WORKSHOP.get(), WorkshopBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof WorkshopBlockEntity be) WorkshopService.claim(sp, be);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof WorkshopBlockEntity be) {
            if (sp.isShiftKeyDown() && sp.getUUID().equals(be.owner())) WorkshopService.toggleWilderness(sp, be);
            else if (sp.isShiftKeyDown() && be.owner() != null) WorkshopService.beginSeizure(sp, be);
            else WorkshopService.status(sp, be);
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.SUCCESS;
    }
}
