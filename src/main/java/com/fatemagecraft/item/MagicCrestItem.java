package com.fatemagecraft.item;

import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Magic Crest removed from its bearer. Using it grafts the crest onto the user (継承), provided
 * they are a magus and do not already carry one; the body rejects a crest in proportion to the
 * magecraft it holds (see {@link com.fatemagecraft.lineage.LineageService#rejectionTicks}).
 */
public class MagicCrestItem extends Item {
    public MagicCrestItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(MagicCrest crest) {
        ItemStack stack = new ItemStack(ModItems.MAGIC_CREST.get());
        stack.set(ModDataComponents.MAGIC_CREST.get(), crest);
        return stack;
    }

    /** The crest leaving {@code bearer}; their Workshop goes with it to the heir. */
    public static ItemStack of(MagicCrest crest, ServerPlayer bearer) {
        ItemStack stack = of(crest);
        stack.set(ModDataComponents.CREST_WORKSHOP.get(), com.fatemagecraft.field.WorkshopService.Heirloom.of(bearer));
        return stack;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        MagicCrest crest = stack.get(ModDataComponents.MAGIC_CREST.get());
        if (crest == null) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;

        MagusData data = ModAttachments.get(sp);
        if (!data.isAwakened()) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.not_awakened").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (data.crest().isPresent() || com.fatemagecraft.matou.Matou.state(sp).carrier()) {   // Crest Worms take the crest's place
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.crest_occupied").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        var heirloom = stack.get(ModDataComponents.CREST_WORKSHOP.get());
        com.fatemagecraft.lineage.LineageService.graft(sp, data, crest);
        stack.consume(1, sp);
        sp.level().playSound(null, sp, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 0.6f);
        sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.crest_grafted", crest.lineage(), crest.tier())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (heirloom != null) com.fatemagecraft.field.WorkshopService.inherit(sp, heirloom);
        MagusSync.sendNow(sp);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public Component getName(ItemStack stack) {
        MagicCrest crest = stack.get(ModDataComponents.MAGIC_CREST.get());
        return crest == null ? super.getName(stack)
                : Component.translatable("item.fatemagecraft.magic_crest.named", crest.lineage(), crest.tier());
    }
}
