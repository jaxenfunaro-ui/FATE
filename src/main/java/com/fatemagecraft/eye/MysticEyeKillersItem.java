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
 * El-Melloi II's protect him from Faker's Compulsion. Every {@link Style} works the same.
 */
public class MysticEyeKillersItem extends Item {
    /**
     * The frames. Shiki Tohno's are the canon Mystic Eye Killers (Aoko's gift, Tsukihime); the
     * others take the shape of glasses TYPE-MOON characters wear (a gap-fill the user approved):
     * Ciel's (Tsukihime), Mikiya Kokutou's and Touko Aozaki's (Kara no Kyoukai), Mash Kyrielight's
     * (Fate/Grand Order).
     */
    public enum Style {
        SHIKI("shiki"), CIEL("ciel"), MIKIYA("mikiya"), TOUKO("touko"), MASH("mash");

        public final String id;

        Style(String id) {
            this.id = id;
        }
    }

    private final Style style;

    public MysticEyeKillersItem(Properties properties, Style style) {
        super(properties);
        this.style = style;
    }

    public Style style() {
        return style;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.eye_killers." + style.id).withStyle(ChatFormatting.DARK_GRAY));
        out.accept(Component.translatable("tooltip.fatemagecraft.eye_killers").withStyle(ChatFormatting.GRAY));
    }
}
