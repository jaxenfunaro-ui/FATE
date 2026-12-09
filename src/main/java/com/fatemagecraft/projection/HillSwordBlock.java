package com.fatemagecraft.projection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A great sword planted tip-down on the hill of swords, the marble's swords "anchored in the
 * ground like grave markers" (TYPE-MOON wiki, "Unlimited Blade Works"), standing two blocks tall,
 * upright or leaning. A structure prop modelled in Blockbench ({@code tools/blockbench/hill_sword.bbmodel});
 * held fast, it drops nothing. Gap-fills: its whole shape (canon shows only blades of every kind).
 */
public class HillSwordBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty LEANING = BooleanProperty.create("leaning");
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);

    public HillSwordBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEANING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEANING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
