package com.fatemagecraft.church;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The Church's Scriptural arms on a player (TYPE-MOON wiki, "Sacraments"). Numbers are a gap-fill.
 * <ul>
 *   <li><b>Ash Lock</b> (灰錠): gloves that become armoured gauntlets, "able to completely block
 *       gunfire at close range". Held in either hand it stops a projectile outright (wearing the
 *       gauntlet down), and in the main hand its blows land harder.</li>
 *   <li><b>Executor's vestments</b>: "enchanted with protection spells ... nearly invincible against
 *       low-caliber bullets" but "can be penetrated by ... melee attacks with a bladed weapon".</li>
 * </ul>
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class ChurchEvents {
    private ChurchEvents() {}

    public static final float ASH_LOCK_BONUS = 5f;

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack held = victim.getItemInHand(hand);
                if (!held.is(ModItems.ASH_LOCK.get())) continue;
                held.hurtAndBreak(1, victim, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                event.setCanceled(true);
                return;
            }
            if (victim.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.EXECUTOR_VESTMENTS.get()))
                event.setAmount(event.getAmount() * Executor.VESTMENT_PROJECTILE_FACTOR);
        } else if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && com.fatemagecraft.util.Damage.isMelee(event.getSource())
                && attacker.getMainHandItem().is(ModItems.ASH_LOCK.get())) {
            event.setAmount(event.getAmount() + ASH_LOCK_BONUS);
        }
    }
}
