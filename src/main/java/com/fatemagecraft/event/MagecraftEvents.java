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
        float amount = event.getAmount();
        // Melee with a reinforced weapon: the attacker is also the direct source.
        if (event.getSource().getEntity() instanceof LivingEntity attacker && event.getSource().getDirectEntity() == attacker) {
            amount *= Reinforcement.outgoingMultiplier(attacker);
        }
        amount *= Reinforcement.incomingMultiplier(event.getEntity());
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
}
