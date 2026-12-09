package com.fatemagecraft.event;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.craft.Projection;
import com.fatemagecraft.magecraft.craft.Reinforcement;
import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

/** Server-side hooks for chanted Magecraft: Reinforcement modifiers, broken chants, fading Projections. */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class MagecraftEvents {
    private MagecraftEvents() {}

    // ---- Reinforcement ----

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (com.fatemagecraft.magecraft.craft.AtlasCrafts.sidestep(event.getEntity(), event.getSource())) {   // Thought Acceleration
            event.setCanceled(true);
            return;
        }
        if (com.fatemagecraft.magecraft.craft.Runes.blocks(event.getEntity(), event.getSource(), event.getAmount())
                || com.fatemagecraft.magecraft.craft.Runes.HeelWard.stops(event.getEntity(), event.getSource())
                || com.fatemagecraft.magecraft.craft.Runes.outsideTheDuel(event.getEntity(), event.getSource())   // rune barriers, the heel ward, Ath nGabla
                || com.fatemagecraft.astromancy.Astromancy.misses(event.getEntity(), event.getSource())   // Turn of Fate
                || com.fatemagecraft.association.Archaeology.etherStops(event.getEntity(), event.getSource())) {   // an Ether jewel
            event.setCanceled(true);
            return;
        }
        if (event.getSource().getEntity() instanceof LivingEntity striker)
            com.fatemagecraft.magecraft.craft.Runes.LookAway.struck(striker);   // striking breaks the look-away rune
        float amount = event.getAmount();
        // Melee with a reinforced weapon: the attacker is also the direct source.
        if (event.getSource().getEntity() instanceof LivingEntity attacker && com.fatemagecraft.util.Damage.isMelee(event.getSource())) {
            amount *= Reinforcement.outgoingMultiplier(attacker);
            amount += com.fatemagecraft.magecraft.craft.Runes.Eihwaz.hardened(attacker);   // Eihwaz: hardened fists
        }
        amount *= Reinforcement.incomingMultiplier(event.getEntity());
        amount *= com.fatemagecraft.magecraft.craft.Runes.RuneArmour.magicFactor(event.getEntity(), event.getSource());   // runic protections
        amount *= com.fatemagecraft.association.ModernTheory.dismantleFactor(event.getEntity(), event.getSource());   // deciphered, undone
        amount *= com.fatemagecraft.witchcraft.WitchCrafts.painFactor(event.getEntity());   // amplified pain
        if (event.getSource().getEntity() instanceof LivingEntity overloaded)
            amount *= com.fatemagecraft.association.Archaeology.blowFactor(overloaded);   // Phantasm Overload
        if (amount != event.getAmount()) event.setAmount(amount);
    }

    // ---- Aria: a hit breaks the chant ----

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) AriaChant.onHurt(player, event.getInflictedDamage());
    }

    // ---- Projection: copies fade wherever they are ----

    /** Every second: fade expired Projections and drop lapsed Reinforcement from the inventory. */
    public static void maintainInventory(ServerPlayer player) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            if (Projection.isExpired(stack, now)) {
                Projection.fadeEffects(level, player.position().add(0, 1, 0), stack);
                player.sendOverlayMessage(Component.translatable("message.fatemagecraft.projection_faded", stack.getHoverName())
                        .withStyle(ChatFormatting.DARK_AQUA));
                inv.setItem(i, ItemStack.EMPTY);
            } else if (stack.has(ModDataComponents.REINFORCED.get()) && Reinforcement.activeLevel(stack, now) == 0) {
                stack.remove(ModDataComponents.REINFORCED.get());
            }
        }
    }

    /** A dropped Projection only lives on the ground as long as it has left. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity item) || event.getLevel().isClientSide()) return;
        long left = Projection.remaining(item.getItem(), event.getLevel().getGameTime());
        if (left < 0) return;
        if (left == 0) {
            event.setCanceled(true);
            return;
        }
        item.lifespan = (int) Math.min(item.lifespan, item.getAge() + left);   // never longer than an ordinary item's
    }

    /** Copies stored in chests fade too; they are swept out whenever the container is opened. */
    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long now = player.level().getGameTime();
        for (Slot slot : event.getContainer().slots) {
            Container c = slot.container;
            if (c == player.getInventory()) continue;
            if (Projection.isExpired(slot.getItem(), now)) slot.set(ItemStack.EMPTY);
        }
    }

    // ---- Projection: a copy made of prana must not become a real item ----
    // Vanilla's repair recipe, anvil and grindstone build fresh stacks from their inputs, which
    // would drop the Projected component: two hollow copies repaired into a permanent item, a
    // traced copy's enchantments moved onto a real one, or ground into experience.

    private static boolean projected(ItemStack s) {
        return !s.isEmpty() && s.has(ModDataComponents.PROJECTED.get());
    }

    @SubscribeEvent
    public static void onAnvil(net.neoforged.neoforge.event.AnvilUpdateEvent event) {
        if (projected(event.getLeft()) || projected(event.getRight())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onGrindstone(net.neoforged.neoforge.event.GrindstoneEvent.OnPlaceItem event) {
        if (projected(event.getTopItem()) || projected(event.getBottomItem())) event.setCanceled(true);
    }

    /** Anything crafted from a projection is itself a projection, fading with the soonest of its inputs. */
    @SubscribeEvent
    public static void onCrafted(net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent event) {
        com.fatemagecraft.magecraft.craft.Projected soonest = null;
        Container grid = event.getInventory();
        for (int i = 0; i < grid.getContainerSize(); i++) {
            var p = grid.getItem(i).get(ModDataComponents.PROJECTED.get());
            if (p != null && (soonest == null || p.expiresAt() < soonest.expiresAt())) soonest = p;
        }
        if (soonest != null && !event.getCrafting().isEmpty()) event.getCrafting().set(ModDataComponents.PROJECTED.get(), soonest);
    }
}
