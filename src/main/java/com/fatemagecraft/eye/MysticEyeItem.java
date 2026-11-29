package com.fatemagecraft.eye;

import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
 * A Mystic Eye taken out of a body, kept preserved like the Rail Zeppelin's specimens (TYPE-MOON
 * wiki, "Mystic Eyeball.jpg": a preserved Mystic Eye of Flame). Worn in the eye slot; it only
 * opens for the body it has been attuned to. Using it while standing in a Ritual Circle ringed by
 * Ritual Pedestals begins the attunement (see {@link EyeRitual}).
 */
public class MysticEyeItem extends Item {
    private final MysticEyeType type;

    public MysticEyeItem(MysticEyeType type, Properties properties) {
        super(properties.stacksTo(1).component(ModDataComponents.EYE_BOND.get(), EyeBond.NONE));
        this.type = type;
    }

    public MysticEyeType type() {
        return type;
    }

    public static EyeBond bond(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.EYE_BOND.get(), EyeBond.NONE);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return EyeRitual.begin(player, player.getItemInHand(hand)) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        MysticEyeType.Rank rank = type.rank();
        out.accept(Component.translatable("tooltip.fatemagecraft.eye_rank", Component.translatable(rank.translationKey()))
                .withColor(rank.color(0)));
        out.accept(Component.translatable(type.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
        EyeBond b = bond(stack);
        out.accept(b.owner().isPresent()
                ? Component.translatable("tooltip.fatemagecraft.eye_attuned").withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.translatable("tooltip.fatemagecraft.eye_unattuned").withStyle(ChatFormatting.DARK_GRAY));
        if (b.artificial()) out.accept(Component.translatable("tooltip.fatemagecraft.eye_artificial").withStyle(ChatFormatting.DARK_AQUA));
    }
}
