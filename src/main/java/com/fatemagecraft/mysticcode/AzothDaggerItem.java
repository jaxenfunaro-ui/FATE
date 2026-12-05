package com.fatemagecraft.mysticcode;

import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;

/**
 * Azoth Sword (アゾット剣): the Tohsaka family's ceremonial dagger. Kirei gave it to Rin, and it
 * is the blade that killed Tokiomi. Its Azoth ("universal solvent") engraving makes it a prana
 * amplifier. It is a supporting tool, not a war weapon.
 * <ul>
 *   <li>Off-hand: −15% to all prana costs (read by {@code PranaService#costMultiplier}).</li>
 *   <li>Melee: +5 damage to magi with open circuits and to Servants
 *       ({@code #fatemagecraft:servants}), since the blade cuts the flow of prana itself.</li>
 * </ul>
 * Passive: no activation needed, so sneak-use does nothing. Used in a Ritual Circle, it is the
 * blade that performs the Origin/Element ritual ({@link com.fatemagecraft.magus.OriginRitual}).
 */
public class AzothDaggerItem extends MysticCodeItem {
    public static final float OFFHAND_COST_MULTIPLIER = 0.85f;
    public static final float ANTI_MAGUS_BONUS = 5.0f;

    public AzothDaggerItem(Properties properties) {
        this(properties, 120f);
    }

    /** For Kirei's Azoth Sword, made the same way with a larger jewel. */
    protected AzothDaggerItem(Properties properties, float capacity) {
        super(properties.sword(ToolMaterial.IRON, 1.0f, -1.6f), capacity);
    }

    @Override protected boolean toggleOnSneakUse() { return false; }

    @Override
    protected net.minecraft.world.InteractionResult useCode(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player,
                                                            net.minecraft.world.InteractionHand hand, ItemStack stack) {
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND && com.fatemagecraft.magus.OriginRitual.begin(player)
                ? net.minecraft.world.InteractionResult.CONSUME : net.minecraft.world.InteractionResult.PASS;
    }

    @Override
    public float costMultiplier(ItemStack stack, EquipmentSlot slot) {
        return slot == EquipmentSlot.OFFHAND ? OFFHAND_COST_MULTIPLIER : 1f;
    }

    @Override
    public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
        boolean magusOpen = victim instanceof Player p && ModAttachments.get(p).circuitsActive();
        boolean servant = victim.is(ModTags.SERVANTS);
        return magusOpen || servant ? ANTI_MAGUS_BONUS : 0f;
    }
}
