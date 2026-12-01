package com.fatemagecraft.jewel;

import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.energy.OdVessel;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A Magecraft Gem. It holds prana from Od infusion and may carry one inscribed craft.
 * Right-clicking breaks it and releases the stored craft at once (see {@link JewelDischarge}).
 */
public class GemItem extends Item implements OdVessel {
    private final GemGrade grade;

    public GemItem(GemGrade grade, Properties properties) {
        super(properties.component(ModDataComponents.JEWEL_CHARGE.get(), JewelCharge.EMPTY));
        this.grade = grade;
    }

    public GemGrade grade() { return grade; }

    public static JewelCharge charge(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.JEWEL_CHARGE.get(), JewelCharge.EMPTY);
    }

    // ---- OdVessel ----
    @Override public float capacity(ItemStack stack) { return grade.capacity(); }
    @Override public float storedOd(ItemStack stack) { return charge(stack).storedOd(); }
    @Override public void setStoredOd(ItemStack stack, float od) {
        stack.set(ModDataComponents.JEWEL_CHARGE.get(), charge(stack).withOd(Mth.clamp(od, 0, grade.capacity())));
    }
    @Override public @Nullable Element resonance(ItemStack stack) { return grade.element(); }

    // ---- Use ----
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // A cut diamond held in a Ritual Circle is offered to Spiritual Surgery. If the rite refuses
        // (closed circuits, missing reagents), it says why; the diamond must not burst instead.
        if (this.grade == GemGrade.DIAMOND && com.fatemagecraft.eye.EyeRitual.circleUnder(player) != null)
            return com.fatemagecraft.eye.EyeRitual.begin(player, player.getItemInHand(hand)) ? InteractionResult.CONSUME : InteractionResult.FAIL;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        return JewelDischarge.discharge(sp, hand, player.getItemInHand(hand), this);
    }

    /**
     * Sneak-use on the Magecraft Table erases the inscription. Vanilla skips the block when the
     * player sneaks with an item in hand, which would fall through to {@link #use} and shatter the gem.
     */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockState(pos).getBlock() instanceof MagecraftTableBlock;
    }

    // ---- Visuals ----
    /** Fully saturated gems glow. */
    @Override public boolean isFoil(ItemStack stack) { return isSaturated(stack) || super.isFoil(stack); }
    @Override public boolean isBarVisible(ItemStack stack) { return storedOd(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.max(1, Math.round(13f * saturation(stack))); }
    @Override public int getBarColor(ItemStack stack) { return grade.color(); }

    /** Charge changes every half-second during infusion, so don't replay the equip animation for them. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        JewelCharge c = charge(stack);
        out.accept(Component.translatable("tooltip.fatemagecraft.stored_od",
                        Mth.floor(c.storedOd()), Mth.floor(grade.capacity()))
                .withStyle(isSaturated(stack) ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        Magecraft craft = c.inscribed().map(ModMagecraft::get).orElse(null);
        out.accept(craft != null
                ? Component.translatable("tooltip.fatemagecraft.inscribed", craft.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.translatable("tooltip.fatemagecraft.uninscribed").withStyle(ChatFormatting.DARK_GRAY));
        Element e = grade.element();
        out.accept(e != null
                ? Component.translatable("tooltip.fatemagecraft.element", Component.translatable(e.translationKey()))
                        .withColor(e.color())
                : Component.translatable("tooltip.fatemagecraft.colourless").withStyle(ChatFormatting.GRAY));
        if (isSaturated(stack))
            out.accept(Component.translatable("tooltip.fatemagecraft.saturated").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }
}
