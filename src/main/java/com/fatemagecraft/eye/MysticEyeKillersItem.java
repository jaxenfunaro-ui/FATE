package com.fatemagecraft.eye;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Mystic Eye Killers (魔眼殺し, TYPE-MOON wiki): a Mystic Code "commonly made into glasses because
 * Mystic Eyes are a power derived from the oculus". Worn on the head, they hold the wearer's own
 * eyes shut (no misfires) and protect them from others' eyes that need eye contact, as Lord
 * El-Melloi II's protect him from Faker's Compulsion.
 */
public class MysticEyeKillersItem extends Item {
    public MysticEyeKillersItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.eye_killers").withStyle(ChatFormatting.GRAY));
    }
}
