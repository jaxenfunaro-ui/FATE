package com.fatemagecraft.mysticcode;

import com.fatemagecraft.eye.EyeRitual;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Bronze-Link Manipulators, Fiore's Coupled Reinforcement Mystic Codes (TYPE-MOON wiki, "Fiore
 * Forvedge Yggdmillennia"): four spider-like arms of a mana-conducting alloy, possessed by four dog
 * spirits; they move by themselves to protect her (auto-mode, cheaper) or at her command, called by
 * name: Jupiter, "Tin arm of Protection", deflects projectiles; Mars, "Iron arm of War", fires mana
 * bullets like a machine gun; Saturn, "Lead arm of Roaring", crushes.
 *
 * <ul>
 *   <li>Held in either hand, Jupiter turns away projectiles on its own for {@value #DEFLECT_COST} prana a
 *       point of damage, from its store.</li>
 *   <li>Sneak-use switches the command between Mars and Saturn; use gives it: Mars fires {@value #BURST}
 *       bullets of {@value #BULLET} at the aimed target, Saturn crushes what is within 4 blocks for
 *       {@value #CRUSH}.</li>
 *   <li>Made by binding four of your tamed wolves' spirits into Unbound Manipulators: sneak-use them in
 *       a Ritual Circle with the wolves near [gap-fill: the rite].</li>
 * </ul>
 * [gap-fill: every number]
 */
public class BronzeLinkItem extends MysticCodeItem {
    public static final float CAPACITY = 400f, DEFLECT_COST = 2f, BULLET = 2f, CRUSH = 14f, COMMAND_COST = 12f;
    public static final int BURST = 5, MARS = 0, SATURN = 1;

    public BronzeLinkItem(Properties p) { super(p, CAPACITY); }

    @Override protected boolean toggleOnSneakUse() { return false; }
    @Override protected String modeKey(ItemStack s) { return state(s).mode() == SATURN ? "mode.fatemagecraft.bronze.saturn" : "mode.fatemagecraft.bronze.mars"; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack s = player.getItemInHand(hand);
        if (p.isShiftKeyDown()) {
            setState(s, state(s).withMode(1 - state(s).mode()));
            p.sendOverlayMessage(Component.translatable(modeKey(s)).withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS_SERVER;
        }
        boolean done = command(p, s);
        if (done) p.getCooldowns().addCooldown(s, 20);
        return done ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Mars or Saturn. Public for tests. */
    public boolean command(ServerPlayer p, ItemStack s) {
        if (!spend(s, p, COMMAND_COST)) return false;
        ServerLevel level = p.level();
        if (state(s).mode() == MARS) {
            LivingEntity t = SignatureCraft.aimed(p, 32);
            MagicFx.beam(p, t != null ? t.getBoundingBox().getCenter() : SignatureCraft.aimEnd(p, 32), 4, 0xE8C878, 0.06f);
            if (t != null) for (int i = 0; i < BURST; i++) {
                t.damageCooldownTime = 0;
                t.hurtServer(level, level.damageSources().indirectMagic(p, p), BULLET);
            }
            level.playSound(null, p, SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1f, 1.8f);
        } else {
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> e != p && !(e instanceof Wolf w && w.isOwnedBy(p)))) {
                t.damageCooldownTime = 0;
                t.hurtServer(level, level.damageSources().playerAttack(p), CRUSH);
            }
            MagicFx.shockwave(level, p.position(), 4f, 0xB08A4A);
            level.playSound(null, p, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8f, 0.7f);
        }
        return true;
    }

    /** Jupiter: a projectile turned away on its own. Returns true if it took the hit. */
    public static boolean deflect(ServerPlayer p, DamageSource source, float amount) {
        if (!source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) return false;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.getItem() instanceof BronzeLinkItem code && code.storedOd(s) >= amount * DEFLECT_COST) {
                code.setStoredOd(s, code.storedOd(s) - amount * DEFLECT_COST);
                MagicFx.sparks(p.level(), p.position().add(0, 1.2, 0), 10, 0.4, 0.4, 0.4, 0xC8A060);
                p.level().playSound(null, p, SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1f, 1.3f);
                return true;
            }
        }
        return false;
    }

    /** The binding rite: four tamed wolves near, in a Ritual Circle. Public for tests. */
    public static boolean bind(ServerPlayer p, ItemStack unbound) {
        List<Wolf> wolves = p.level().getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(8), w -> w.isTame() && w.isOwnedBy(p));
        if (EyeRitual.circleUnder(p) == null || wolves.size() < 4) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.bronze_needs_wolves").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        for (Wolf w : wolves.subList(0, 4)) {
            MagicFx.stream(p.level(), MagicFx.mote(0xE8E0D0), w.getBoundingBox().getCenter(), p.getBoundingBox().getCenter(), 3);
            w.discard();
        }
        unbound.shrink(1);
        ItemStack arms = new ItemStack(ModItems.BRONZE_LINK.get());
        if (!p.getInventory().add(arms)) p.spawnAtLocation(p.level(), arms);
        p.level().playSound(null, p, SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 1f, 0.8f);
        return true;
    }

    /** The arms before the four spirits are bound into them. */
    public static class Unbound extends net.minecraft.world.item.Item {
        public Unbound(Properties p) { super(p); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            return p.isShiftKeyDown() && bind(p, player.getItemInHand(hand)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        }
    }
}
