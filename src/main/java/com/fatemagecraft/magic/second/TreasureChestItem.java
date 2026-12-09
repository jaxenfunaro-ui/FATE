package com.fatemagecraft.magic.second;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/**
 * Zelretch's Treasure Chest (TYPE-MOON wiki, "Second Magic"): a "magical chest" granted to the Tohsaka
 * House, with a spatial distortion inside made by applying the Second Magic; its dimensions bend to
 * its contents so most things fit. Rin keeps the Kaleidostick and the Jeweled Sword's blueprints in it.
 * Use it to open six rows of room, kept in the chest itself.
 * Gap-fills: it is carried as an item, not placed; how much it holds. Left out: an hour inside being a
 * day outside (no one can climb in), the cellphone to a parallel future (a gag).
 */
public class TreasureChestItem extends Item {
    public static final int SIZE = 54;

    public TreasureChestItem(Properties p) { super(p.stacksTo(1).component(DataComponents.CONTAINER, ItemContainerContents.EMPTY)); }

    /** The chest's contents as a container that writes every change back into {@code chest}. Public for tests. */
    public static SimpleContainer open(ItemStack chest) {
        NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        chest.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        return new SimpleContainer(items.toArray(ItemStack[]::new)) {
            @Override
            public void setChanged() {
                super.setChanged();
                chest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
            }
        };
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack chest = player.getItemInHand(hand);
        int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new Menu(id, inv, open(chest), chest, slot), chest.getHoverName()));
        level.playSound(null, player, SoundEvents.ENDER_CHEST_OPEN, SoundSource.PLAYERS, 0.8f, 1.3f);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** A six-row chest that will not let the open Treasure Chest itself be moved (it would lose its contents). */
    static final class Menu extends ChestMenu {
        private final ItemStack chest;
        private final int slot;

        Menu(int id, Inventory inv, SimpleContainer c, ItemStack chest, int slot) {
            super(MenuType.GENERIC_9x6, id, inv, c, 6);
            this.chest = chest;
            this.slot = slot;
        }

        @Override
        public void clicked(int index, int button, ContainerInput type, Player player) {
            if (index >= 0 && index < slots.size() && slots.get(index).getItem() == chest) return;
            if (type == ContainerInput.SWAP && button == slot) return;
            super.clicked(index, button, type, player);
        }

        @Override
        public boolean stillValid(Player player) {
            return player.getInventory().getItem(slot) == chest;
        }
    }
}
