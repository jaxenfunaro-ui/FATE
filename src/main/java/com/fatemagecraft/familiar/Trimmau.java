package com.fatemagecraft.familiar;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Trimmau. TYPE-MOON wiki: "After Kayneth El-Melloi Archibald was defeated... Lord El-Melloi II
 * inherited the Mystic Code and helped Reines El-Melloi Archisorte reprogram it into a
 * 'multi-purpose maid golem'." Using the Volumen Hydrargyrum on a Magecraft Table with circuits open
 * reprograms it ({@value #COST} prana); dismissing her, or her falling, returns the Mystic Code.
 */
public final class Trimmau {
    private Trimmau() {}

    public static final float COST = 60f;

    public static InteractionResult reprogram(ServerPlayer player, ItemStack volumen, BlockPos table) {
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened() || !data.circuitsActive())
            return fail(player, "message.fatemagecraft.table_needs_circuits");
        if (!FamiliarService.familiars(player, FamiliarKind.TRIMMAU).isEmpty())
            return fail(player, "message.fatemagecraft.trimmau_exists");
        if (!PranaService.channel(player, data, COST, null).success())
            return fail(player, "message.fatemagecraft.insufficient_prana");
        volumen.shrink(1);
        FamiliarEntity.spawn(player.level(), FamiliarTypes.of(FamiliarKind.TRIMMAU), player, Vec3.atCenterOf(table).add(0, 0.6, 1.2));
        player.level().playSound(null, table, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1f, 0.6f);
        player.sendSystemMessage(Component.translatable("message.fatemagecraft.trimmau_made").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        MagusSync.sendNow(player);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult fail(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
        return InteractionResult.FAIL;
    }
}
