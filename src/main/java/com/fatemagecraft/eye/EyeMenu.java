package com.fatemagecraft.eye;

import com.fatemagecraft.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The eye slot: one Mystic Eye, swapped freely like armour (the user's choice). On the server the
 * slot is backed by the player's {@link EyeState}; taking the eye out closes it.
 */
public class EyeMenu extends AbstractContainerMenu {
    public static final int EYE_X = 80, EYE_Y = 20;
    private final Container eye;

    /** Client side. */
    public EyeMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(1));
    }

    public EyeMenu(int id, Inventory inventory, Container eye) {
        super(ModMenus.EYES.get(), id);
        this.eye = eye;
        addSlot(new Slot(eye, 0, EYE_X, EYE_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof MysticEyeItem;
            }
        });
        addStandardInventorySlots(inventory, 8, 51);
    }

    /** The server-side slot, writing every change straight to the player's eye state. */
    public static Container slotFor(Player player) {
        SimpleContainer c = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                EyeService.setEye(player, getItem(0));
            }
        };
        c.setItem(0, EyeService.state(player).eye().copy());
        return c;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!(stack.getItem() instanceof MysticEyeItem) || !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }
}
