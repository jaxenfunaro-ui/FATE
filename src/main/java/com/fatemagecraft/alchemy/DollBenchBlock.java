package com.fatemagecraft.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The Doll-maker's Bench: an empty hand builds a combat puppet, a ruby a brass bird, a Mystic Eye an eye automaton, a Blood Vial a puppet body. See {@link Puppetry}. */
public class DollBenchBlock extends Block {
    public DollBenchBlock(Properties p) { super(p); }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !Puppetry.buildsFrom(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer sp) Puppetry.build(sp, stack, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) Puppetry.build(sp, ItemStack.EMPTY, pos);
        return InteractionResult.SUCCESS;
    }
}
