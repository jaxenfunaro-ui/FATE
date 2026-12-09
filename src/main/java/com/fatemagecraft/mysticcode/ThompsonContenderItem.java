package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magecraft.craft.OriginBullet;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.registry.ModDataComponents;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Kiritsugu Emiya's Thompson Contender. TYPE-MOON wiki ("Thompson Contender"): a break-open
 * single-shot pistol with a 14-inch barrel in .30-06 Springfield and a magically modified firing
 * pin, walnut grip and forearm; it fires the Origin Bullets ground from his ribs.
 *
 * <ul>
 *   <li>One round in the chamber (kept in the {@link MysticCodeState} mode: empty, ordinary, Origin).</li>
 *   <li>Use when empty: break it open and load the round in the other hand, else an ordinary round,
 *       else an Origin Bullet, from the inventory.</li>
 *   <li>Use when loaded: fire {@value #RANGE} blocks. An ordinary round hits for {@value #ROUND_DAMAGE};
 *       an Origin Bullet strikes as the Origin's own (circuits cut and bound back for a magus defending
 *       with magecraft, a Severed wound for anything else) at Mystery {@value #ORIGIN_MYSTERY}.</li>
 * </ul>
 * [gap-fill: every number, and the loading order]
 */
public class ThompsonContenderItem extends Item {
    public static final double RANGE = 64;
    public static final float ROUND_DAMAGE = 12f;
    public static final float ORIGIN_MYSTERY = 3f;
    public static final int EMPTY = 0, ROUND = 1, ORIGIN = 2;

    public ThompsonContenderItem(Properties p) {
        super(p.component(ModDataComponents.MYSTIC_CODE.get(), MysticCodeState.EMPTY));
    }

    public static int chamber(ItemStack gun) { return MysticCodeItem.state(gun).mode(); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack gun = player.getItemInHand(hand);
        boolean done = chamber(gun) == EMPTY ? load(sp, hand) : fire(sp, gun);
        if (done) player.getCooldowns().addCooldown(gun, reloadTicks(player));
        return done ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** 20 ticks; under Time Alter Kiritsugu breaks it open and reloads at his body's speed [gap-fill]. */
    public static int reloadTicks(Player player) { return 20 / com.fatemagecraft.emiya.TimeAlter.speed(player); }

    /** Loads one round: the other hand's first, then ordinary rounds, then Origin Bullets. Public for tests. */
    public static boolean load(ServerPlayer p, InteractionHand hand) {
        ItemStack gun = p.getItemInHand(hand);
        ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        ItemStack round = isRound(other) ? other : find(p, ModItems.CONTENDER_ROUND.get());
        if (round.isEmpty()) round = find(p, ModItems.ORIGIN_BULLET_ITEM.get());
        if (round.isEmpty()) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.contender_no_rounds").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        int kind = round.is(ModItems.ORIGIN_BULLET_ITEM.get()) ? ORIGIN : ROUND;
        round.shrink(1);
        MysticCodeItem.setState(gun, MysticCodeItem.state(gun).withMode(kind));
        p.level().playSound(null, p, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1f, 1.4f);
        return true;
    }

    /** Fires the chambered round down the aim. Public for tests. */
    public static boolean fire(ServerPlayer p, ItemStack gun) {
        int kind = chamber(gun);
        if (kind == EMPTY) return false;
        MysticCodeItem.setState(gun, MysticCodeItem.state(gun).withMode(EMPTY));
        ServerLevel level = p.level();
        LivingEntity target = SignatureCraft.aimed(p, RANGE);
        Vec3 end = target != null ? target.getBoundingBox().getCenter() : SignatureCraft.aimEnd(p, RANGE);
        level.playSound(null, p, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.9f, 1.8f);
        MagicFx.beam(p, end, 3, kind == ORIGIN ? 0x9A9AA8 : 0xE8D8B0, 0.12f);
        MagicFx.sparks(level, p.getEyePosition().add(p.getLookAngle().scale(1.2)), 6, 0.05, 0.05, 0.05, 0xFFD27A);
        if (target == null) return true;
        if (kind == ORIGIN) OriginBullet.hit(p, level, target, ORIGIN_MYSTERY);
        else {
            target.damageCooldownTime = 0;
            target.hurtServer(level, level.damageSources().playerAttack(p), ROUND_DAMAGE);
        }
        return true;
    }

    private static boolean isRound(ItemStack s) {
        return s.is(ModItems.CONTENDER_ROUND.get()) || s.is(ModItems.ORIGIN_BULLET_ITEM.get());
    }

    private static ItemStack find(Player p, Item item) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).is(item)) return p.getInventory().getItem(i);
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.contender_" + switch (chamber(stack)) {
            case ROUND -> "round"; case ORIGIN -> "origin"; default -> "empty"; }).withStyle(ChatFormatting.GRAY));
    }
}
