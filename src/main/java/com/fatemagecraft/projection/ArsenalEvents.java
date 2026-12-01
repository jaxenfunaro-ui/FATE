package com.fatemagecraft.projection;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModTags;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Archer's arsenal at work: a held Kanshou-and-Bakuya pair "raises magical and physical
 * resistance" (canon); Overedge lengthens and hardens the pair; and a traced copy of a Noble
 * Phantasm comes out "one rank lower" than the original (canon), here one point of attack damage.
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class ArsenalEvents {
    private ArsenalEvents() {}

    private static final Identifier OVEREDGE_DAMAGE = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "overedge_damage");
    private static final Identifier OVEREDGE_REACH = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "overedge_reach");
    private static final Identifier RANK_LOWER = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "traced_rank_lower");

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide() || p.tickCount % 20 != 0) return;
        if (ArsenalItems.MarriedBlade.heldAsPair(p))
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 30, 0, true, false, true));
    }

    @SubscribeEvent
    public static void onAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        // Overedge lasts while the Reinforcement does (the flag itself was never removed).
        if (stack.has(ProjectionRegistry.OVEREDGE.get()) && stack.has(com.fatemagecraft.registry.ModDataComponents.REINFORCED.get())) {
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(OVEREDGE_DAMAGE, 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            event.addModifier(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(OVEREDGE_REACH, 1.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        }
        if (stack.is(ModTags.NOBLE_PHANTASMS) && StructuralGrasp.isTraced(stack))
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(RANK_LOWER, -1.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
    }
}
