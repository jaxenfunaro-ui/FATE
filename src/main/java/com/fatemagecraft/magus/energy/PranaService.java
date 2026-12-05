package com.fatemagecraft.magus.energy;

import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.mysticcode.MysticCodeItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Converting Od and Mana into Magical Energy (魔力) for a single action.
 *
 * <p>Rules:
 * <ol>
 *   <li>Circuits must be open. A closed circuit system cannot refine anything.</li>
 *   <li>Effective cost = base × (0.7 if the craft matches one of the caster's elements) ÷ quality.</li>
 *   <li>Greater Source Mana already drawn into the circuits is spent first, then Od.</li>
 *   <li>Pushing more than {@link MagusData#outputCap()} through the circuits in one action is
 *       allowed but overdraws them: the excess becomes Circuit Heat.</li>
 * </ol>
 * Used by every Magecraft in later phases; kept free of Minecraft side effects so it is unit-testable.
 */
public final class PranaService {
    private PranaService() {}

    public enum Failure { CIRCUITS_CLOSED, INSUFFICIENT_ENERGY }

    /**
     * @param paid     total prana drawn
     * @param overdraw fraction of the output cap exceeded (0 if none)
     * @param failure  why the action failed, or {@code null} on success
     */
    public record Result(float paid, float overdraw, @Nullable Failure failure) {
        public boolean success() { return failure == null; }
    }

    public static float effectiveCost(MagusData data, float baseCost, @Nullable Element element) {
        float cost = baseCost / data.circuitQuality();
        if (element != null && data.hasElement(element)) cost *= MagusBalance.ELEMENT_MATCH_COST;
        return cost;
    }

    /** Whether {@link #channel} would succeed, without mutating anything. */
    public static boolean canAfford(MagusData data, float baseCost, @Nullable Element element) {
        return data.circuitsActive() && data.mana() + data.od() >= effectiveCost(data, baseCost, element);
    }

    /**
     * Product of cost multipliers from Mystic Codes held in either hand (e.g. the Azoth Dagger in
     * the off-hand amplifies prana for a 15% saving).
     */
    public static float costMultiplier(Player player) {
        float m = 1f;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.getItem() instanceof MysticCodeItem code) m *= code.costMultiplier(stack, slot);
        }
        // A magus works cheapest in their own Workshop.
        return m * com.fatemagecraft.field.WorkshopService.costMultiplier(player);
    }

    /** Player-aware channel: applies held Mystic Code modifiers to the base cost. */
    public static Result channel(Player player, MagusData data, float baseCost, @Nullable Element element) {
        float cost = baseCost * costMultiplier(player);
        // Tokiomi's jewel staff pays a whole cost from its jewel, sparing the circuits.
        if (data.circuitsActive()) {
            float due = effectiveCost(data, cost, element);
            if (com.fatemagecraft.mysticcode.JewelStaffItem.pay(player, due)) return new Result(due, 0, null);
        }
        return channel(data, cost, element);
    }

    public static Result channel(MagusData data, float baseCost, @Nullable Element element) {
        if (!data.circuitsActive()) return new Result(0, 0, Failure.CIRCUITS_CLOSED);
        float cost = effectiveCost(data, baseCost, element);
        if (data.mana() + data.od() < cost) return new Result(0, 0, Failure.INSUFFICIENT_ENERGY);

        float fromMana = Math.min(data.mana(), cost);
        data.setMana(data.mana() - fromMana);
        data.setOd(data.od() - (cost - fromMana));

        float overdraw = Math.max(0, cost / data.outputCap() - 1f);
        if (overdraw > 0) data.setCircuitHeat(data.circuitHeat() + overdraw * MagusBalance.HEAT_PER_OVERDRAW);
        return new Result(cost, overdraw, null);
    }
}
