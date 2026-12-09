package com.fatemagecraft.mysticcode;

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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.function.Consumer;

/**
 * Kairi Sisigou's shotgun (TYPE-MOON wiki, "Kairi Sisigou"): an unbranded sawed-off side-by-side whose
 * firing pin and other parts are treated with rituals, so he need not aim. It fires human fingers
 * that join Gandr's curse to physical force: subsonic, homing on body heat like a snake, burrowing to
 * the heart and bursting as a curse; two shots, then reload.
 *
 * <ul>
 *   <li>Use empty: load two Finger Shells. Use loaded: the shot finds the nearest living thing ahead
 *       within {@value #RANGE} blocks without aiming, for {@value #DAMAGE} and a burst of curse
 *       ({@value #CURSE} more, Weakness and Wither).</li>
 * </ul>
 * [gap-fill: every number, the cone it seeks in]
 */
public class SisigouShotgunItem extends Item {
    public static final double RANGE = 24;
    public static final float DAMAGE = 8f, CURSE = 4f;

    public SisigouShotgunItem(Properties p) {
        super(p.component(ModDataComponents.MYSTIC_CODE.get(), MysticCodeState.EMPTY));
    }

    public static int loaded(ItemStack gun) { return MysticCodeItem.state(gun).mode(); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack gun = player.getItemInHand(hand);
        boolean done = loaded(gun) == 0 ? reload(p, gun) : fire(p, gun);
        if (done) player.getCooldowns().addCooldown(gun, 10);
        return done ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Public for tests. */
    public static boolean reload(ServerPlayer p, ItemStack gun) {
        int took = 0;
        for (int i = 0; i < p.getInventory().getContainerSize() && took < 2; i++) {
            ItemStack s = p.getInventory().getItem(i);
            while (s.is(ModItems.FINGER_SHELL.get()) && !s.isEmpty() && took < 2) { s.shrink(1); took++; }
        }
        if (took == 0) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.contender_no_rounds").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        MysticCodeItem.setState(gun, MysticCodeItem.state(gun).withMode(took));
        p.level().playSound(null, p, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1f, 0.8f);
        return true;
    }

    /** Public for tests. */
    public static boolean fire(ServerPlayer p, ItemStack gun) {
        if (loaded(gun) == 0) return false;
        MysticCodeItem.setState(gun, MysticCodeItem.state(gun).withMode(loaded(gun) - 1));
        ServerLevel level = p.level();
        level.playSound(null, p, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
        LivingEntity t = seek(p);
        if (t == null) return true;
        MagicFx.stream(level, MagicFx.mote(0x8B0A1A), p.getEyePosition(), t.getBoundingBox().getCenter(), 3);
        MagicFx.curse(level, t.getBoundingBox().getCenter(), 12, 0.2, 0.03);
        t.damageCooldownTime = 0;
        t.hurtServer(level, level.damageSources().playerAttack(p), DAMAGE);
        t.damageCooldownTime = 0;
        t.hurtServer(level, level.damageSources().indirectMagic(p, p), CURSE);
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));
        t.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        return true;
    }

    /** The warm body nearest ahead: no aim needed. */
    static @Nullable LivingEntity seek(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RANGE), e -> e != p && e.isAlive()
                        && !(e instanceof TamableAnimal t && t.isOwnedBy(p))
                        && e.position().subtract(p.position()).normalize().dot(look) > 0.6 && p.hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("tooltip.fatemagecraft.shotgun_loaded", loaded(stack)).withStyle(ChatFormatting.GRAY));
    }
}
