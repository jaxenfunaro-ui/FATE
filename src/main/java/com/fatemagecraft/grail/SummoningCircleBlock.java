package com.fatemagecraft.grail;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The summoning circle, drawn on the ground: "a ring of purification carved around a ring of four purging
 * circles, surrounding a ward of summoning" (TYPE-MOON wiki "Servant"). Use it, a catalyst in hand or none,
 * to perform the Summoning Ritual ({@link Summoning}); sneak with an empty hand to work Spiritual Evocation
 * ({@link SpiritualEvocation}). It is drawn three blocks across around its block.
 */
public class SummoningCircleBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 0.5, 16);

    public SummoningCircleBlock(Properties p) { super(p); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        return Summoning.summon(sp, pos, stack).isPresent() ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (sp.isShiftKeyDown())   // empty-handed and sneaking: Spiritual Evocation, not a summoning
            return SpiritualEvocation.perform(sp, pos, sp.getRandom().nextFloat()).isPresent() ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        return Summoning.summon(sp, pos, ItemStack.EMPTY).isPresent() ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }
}
