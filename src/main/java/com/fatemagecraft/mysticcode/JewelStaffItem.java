package com.fatemagecraft.mysticcode;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Tokiomi Tohsaka's jewel staff. TYPE-MOON wiki ("Tokiomi Tohsaka", "Mystic Code"): a staff topped
 * with a jewel into which he stored magical energy "for many years"; it "allowed him to cast powerful
 * spells quickly" and "was not used up after a single use", unlike Rin's jewels.
 *
 * <ul>
 *   <li>Filled like a gem (Od infusion, or blood dripped on it), up to {@value #CAPACITY} prana.</li>
 *   <li>Held in either hand, it pays a whole craft's cost from its jewel when it can, sparing the
 *       circuits (and their heat), and halves the verses of every chant (never below one).</li>
 *   <li>It never breaks.</li>
 * </ul>
 * [gap-fill: the capacity, the halved Aria, paying all-or-nothing]
 */
public class JewelStaffItem extends MysticCodeItem {
    public static final float CAPACITY = 1500f;

    public JewelStaffItem(Properties p) { super(p, CAPACITY); }

    @Override protected boolean toggleOnSneakUse() { return false; }

    /** The staff in the player's hands, or empty. */
    public static ItemStack held(Player p) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND})
            if (p.getItemBySlot(s).getItem() instanceof JewelStaffItem) return p.getItemBySlot(s);
        return ItemStack.EMPTY;
    }

    /** Pays {@code cost} from a held staff's jewel if it holds that much; false (nothing taken) otherwise. */
    public static boolean pay(Player p, float cost) {
        ItemStack staff = held(p);
        if (!(staff.getItem() instanceof JewelStaffItem item) || item.storedOd(staff) < cost) return false;
        item.setStoredOd(staff, item.storedOd(staff) - cost);
        return true;
    }

    /** Verses a chant needs with the staff in hand. */
    public static int verses(Player p, int required) {
        return held(p).isEmpty() ? required : Math.max(1, (required + 1) / 2);
    }
}
