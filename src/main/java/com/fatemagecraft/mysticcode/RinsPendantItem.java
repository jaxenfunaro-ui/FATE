package com.fatemagecraft.mysticcode;

import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Rin's Pendant. TYPE-MOON wiki ("Rin Tohsaka"): a 100-year-old Tohsaka heirloom, the household's
 * greatest jewel, holding about ten years of magical energy; it has enough to revive someone near
 * death, and Rin spends it to rebuild Shirou's heart. Drained, it is an ordinary expensive jewel.
 *
 * <ul>
 *   <li>Filled like a gem up to {@value #CAPACITY}; at Od infusion rates that takes days.</li>
 *   <li>Full, used on a player or villager at or below {@value #DYING} health: they are made whole
 *       and their effects cleared, and the pendant becomes the Spent Pendant.</li>
 * </ul>
 * Its part as Archer's catalyst waits for the Holy Grail War.
 * [gap-fill: the capacity, the health threshold, who it can save]
 */
public class RinsPendantItem extends MysticCodeItem {
    public static final float CAPACITY = 3000f;
    public static final float DYING = 4f;

    public RinsPendantItem(Properties p) { super(p, CAPACITY); }

    @Override protected boolean toggleOnSneakUse() { return false; }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        return save(sp, hand, target) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Spends the pendant on a dying life. Public for tests. */
    public static boolean save(ServerPlayer p, InteractionHand hand, LivingEntity target) {
        ItemStack stack = p.getItemInHand(hand);
        if (!(stack.getItem() instanceof RinsPendantItem pendant) || !(target instanceof Player || target instanceof AbstractVillager)) return false;
        if (!pendant.isSaturated(stack)) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendant_not_full").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (target.getHealth() > DYING) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendant_not_dying").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        target.removeAllEffects();
        target.setHealth(target.getMaxHealth());
        ServerLevel level = p.level();
        MagicFx.shards(level, target.getBoundingBox().getCenter(), 30, 0.25, 0xEE3557);
        MagicFx.motes(level, target.getBoundingBox().getCenter(), 40, 0.8, 0.05, 0xFF6683);
        level.playSound(null, target, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 1.2f);
        p.setItemInHand(hand, new ItemStack(ModItems.SPENT_PENDANT.get()));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.pendant_spent").withStyle(ChatFormatting.RED), true);
        return true;
    }
}
