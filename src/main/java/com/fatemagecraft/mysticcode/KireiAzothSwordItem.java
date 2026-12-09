package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModTags;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Kirei's Azoth Sword. TYPE-MOON wiki ("Azoth Sword"): Tokiomi gave it to Kirei, crafted from Tohsaka
 * heirloom jewels "in much the same manner" as his staff, with "AZOTH" carved into the jewel. Anyone
 * can fill it with magical energy and set it off with the word "läßt"; it works as a wand for drawing
 * magic circles; slaying something like a Servant can make it crumble at once.
 *
 * <ul>
 *   <li>Everything the Azoth Dagger does (off-hand discount, the anti-magus edge, the Origin ritual).</li>
 *   <li>Holds {@value #CAPACITY} prana. A sneaking stab with at least {@value #MIN_RELEASE} in it says
 *       "läßt": all of it is released into the wound for {@code prana × 0.12} more (the Jewel Burst rate).
 *       A Servant, or anything of 100+ health, slain by the release crumbles the sword.</li>
 *   <li>Sneak-use on the ground with open circuits draws a Ritual Circle there for {@value #DRAW_COST}
 *       prana, claimed by the drawer.</li>
 * </ul>
 * [gap-fill: the numbers, the release on a sneaking stab, which kills crumble it]
 */
public class KireiAzothSwordItem extends AzothDaggerItem {
    public static final float CAPACITY = 1000f;
    public static final float MIN_RELEASE = 50f;
    public static final float DRAW_COST = 20f;
    public static final float RELEASE_RATE = 0.12f;

    public KireiAzothSwordItem(Properties p) { super(p, CAPACITY); }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof ServerPlayer p && p.isShiftKeyDown()) release(stack, p, target);
    }

    /** "läßt": the stored prana goes into the wound. Public for tests. */
    public void release(ItemStack stack, ServerPlayer p, LivingEntity target) {
        float prana = storedOd(stack);
        if (prana < MIN_RELEASE || !(p.level() instanceof ServerLevel level)) return;
        setStoredOd(stack, 0);
        target.damageCooldownTime = 0;
        target.hurtServer(level, level.damageSources().indirectMagic(p, p), prana * RELEASE_RATE);
        MagicFx.shards(level, target.getBoundingBox().getCenter(), 18, 0.35, 0xCC1B40);
        MagicFx.shockwave(level, target.getBoundingBox().getCenter(), 2.5f, 0xEE3557);
        level.playSound(null, target, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.azoth_release").withStyle(ChatFormatting.RED), true);
        if (!target.isAlive() && (target.is(ModTags.SERVANTS) || target.getMaxHealth() >= 100f)) {
            stack.shrink(1);
            level.playSound(null, p, SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1f, 0.8f);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.azoth_crumbles").withStyle(ChatFormatting.GRAY), true);
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !p.isShiftKeyDown() || ctx.getClickedFace() != Direction.UP)
            return super.useOn(ctx);
        return drawCircle(p, ctx.getItemInHand(), ctx.getClickedPos().above()) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Draws a Ritual Circle at {@code at}, owned by the drawer. Public for tests. */
    public boolean drawCircle(ServerPlayer p, ItemStack stack, BlockPos at) {
        ServerLevel level = p.level();
        MagusData d = ModAttachments.get(p);
        if (!d.circuitsActive() || !level.getBlockState(at).canBeReplaced()
                || !ModBlocks.RITUAL_CIRCLE.get().defaultBlockState().canSurvive(level, at) || !spend(stack, p, DRAW_COST)) return false;
        level.setBlockAndUpdate(at, ModBlocks.RITUAL_CIRCLE.get().defaultBlockState());
        if (level.getBlockEntity(at) instanceof com.fatemagecraft.field.BoundedFieldBlockEntity be) be.claim(p);
        MagicFx.glyphs(level, net.minecraft.world.phys.Vec3.atBottomCenterOf(at).add(0, 0.1, 0), 12, 0.6, 0xF2C45A);
        level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.6f);
        return true;
    }
}
