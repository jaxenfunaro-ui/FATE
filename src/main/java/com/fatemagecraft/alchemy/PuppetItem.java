package com.fatemagecraft.alchemy;

import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.registry.ModDataComponents;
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

/** A puppet from the Doll-maker's Bench; using it sets the doll down as a familiar. See {@link Puppetry}. */
public class PuppetItem extends Item {
    private final FamiliarKind kind;

    public PuppetItem(FamiliarKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        return Puppetry.release(sp, player.getItemInHand(hand), kind) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        MysticEyeType eye = stack.get(ModDataComponents.AUTOMATON_EYE.get());
        if (eye != null) out.accept(Component.translatable(eye.translationKey()).withColor(eye.rank().color(0)));
        out.accept(Component.translatable("tooltip.fatemagecraft." + kind.id()).withStyle(ChatFormatting.GRAY));
    }
}
