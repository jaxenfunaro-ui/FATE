package com.fatemagecraft.familiar;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Degen (épée): Illya "can also transform them into a Degen" (Illyasviel von Einzbern, Engel Lied).
 * Use your own Zähre with an empty hand to take it up as this wire rapier; sneak-use the Degen to let
 * it fly as Zähre again.
 */
public class DegenItem extends Item {
    public DegenItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        // A projected Degen is an image of the épée, not Illya's hair: it cannot become a familiar.
        if (player.getItemInHand(hand).has(com.fatemagecraft.registry.ModDataComponents.PROJECTED.get())) return InteractionResult.FAIL;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        FamiliarEntity.spawn(sp.level(), FamiliarTypes.of(FamiliarKind.ZAHRE), sp, sp.position().add(0, 2.4, 0));
        stack.shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.degen").withStyle(ChatFormatting.GRAY));
    }
}
