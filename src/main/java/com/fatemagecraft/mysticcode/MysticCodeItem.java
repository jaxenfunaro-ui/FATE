package com.fatemagecraft.mysticcode;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.OdVessel;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Base class for Mystic Codes (礼装): tools that a magus has prepared to extend their thaumaturgy.
 *
 * <p>Gives every code:
 * <ul>
 *   <li>a {@link MysticCodeState} Data Component (own Od reservoir, active flag, mode);</li>
 *   <li>Od infusion support via {@link OdVessel} (sneak with circuits open, as with gems);</li>
 *   <li>{@link #spend}: draws from the code's reservoir first, then from the wielder's circuits;</li>
 *   <li>an active-tick hook that runs while the code is awake anywhere in the inventory, with
 *       upkeep charged every {@value #UPKEEP_INTERVAL} ticks;</li>
 *   <li>a cost-multiplier hook read by {@link PranaService#costMultiplier};</li>
 *   <li>standard tooltip, bar and glint.</li>
 * </ul>
 */
public abstract class MysticCodeItem extends Item implements OdVessel {
    protected static final int UPKEEP_INTERVAL = 20;

    private final float capacity;

    protected MysticCodeItem(Properties properties, float capacity) {
        super(properties.component(ModDataComponents.MYSTIC_CODE.get(), MysticCodeState.EMPTY));
        this.capacity = capacity;
    }

    // =====================================================================================
    // State
    // =====================================================================================

    public static MysticCodeState state(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.MYSTIC_CODE.get(), MysticCodeState.EMPTY);
    }

    public static void setState(ItemStack stack, MysticCodeState state) {
        stack.set(ModDataComponents.MYSTIC_CODE.get(), state);
    }

    public boolean isActive(ItemStack stack) { return state(stack).active(); }

    @Override public float capacity(ItemStack stack) { return capacity; }
    @Override public float storedOd(ItemStack stack) { return state(stack).storedOd(); }
    @Override public void setStoredOd(ItemStack stack, float od) {
        setState(stack, state(stack).withOd(Mth.clamp(od, 0, capacity)));
    }

    // =====================================================================================
    // Energy
    // =====================================================================================

    /**
     * Pays {@code amount} prana: the code's own reservoir first, then the wielder's circuits
     * through {@link PranaService} (which requires them open). Returns whether it was paid.
     */
    protected boolean spend(ItemStack stack, ServerPlayer player, float amount) {
        float stored = storedOd(stack);
        if (stored >= amount) {
            setStoredOd(stack, stored - amount);
            return true;
        }
        MagusData data = ModAttachments.get(player);
        float remainder = amount - stored;
        if (!PranaService.canAfford(data, remainder * PranaService.costMultiplier(player), null)) return false;
        setStoredOd(stack, 0);
        return PranaService.channel(player, data, remainder, null).success();
    }

    /** Multiplier this code applies to its wielder's prana costs while in {@code slot}. */
    public float costMultiplier(ItemStack stack, EquipmentSlot slot) { return 1f; }

    /** Prana per {@value #UPKEEP_INTERVAL} ticks to stay awake. Taken from the reservoir only. */
    protected float upkeep(ItemStack stack) { return 0f; }

    // =====================================================================================
    // Behaviour hooks
    // =====================================================================================

    /** Whether sneak-use toggles the active state. Codes with richer mode cycles override. */
    protected boolean toggleOnSneakUse() { return true; }

    /** Non-sneak use. Default: no action. */
    protected InteractionResult useCode(ServerLevel level, ServerPlayer player, InteractionHand hand, ItemStack stack) {
        return InteractionResult.PASS;
    }

    /** Called every tick while the code is active and carried by a player. */
    protected void activeTick(ItemStack stack, ServerLevel level, ServerPlayer player, @Nullable EquipmentSlot slot) {}

    protected void onActivated(ItemStack stack, ServerPlayer player) {}
    protected void onDeactivated(ItemStack stack, ServerPlayer player) {}

    /** Optional mode label for the tooltip (translation key). */
    protected @Nullable String modeKey(ItemStack stack) { return null; }

    public void setActive(ItemStack stack, ServerPlayer player, boolean active) {
        if (isActive(stack) == active) return;
        setState(stack, state(stack).withActive(active));
        if (active) onActivated(stack, player); else onDeactivated(stack, player);
    }

    // =====================================================================================
    // Item overrides
    // =====================================================================================

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (sp.isShiftKeyDown() && toggleOnSneakUse()) {
            setActive(stack, sp, !isActive(stack));
            sp.sendOverlayMessage(Component.translatable(isActive(stack)
                    ? "message.fatemagecraft.code_awakened" : "message.fatemagecraft.code_dormant", getName(stack)));
            return InteractionResult.SUCCESS_SERVER;
        }
        return useCode(sp.level(), sp, hand, stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player) || !isActive(stack)) return;
        float upkeep = upkeep(stack);
        if (upkeep > 0 && player.tickCount % UPKEEP_INTERVAL == 0) {
            if (storedOd(stack) < upkeep) {
                setActive(stack, player, false);
                player.sendOverlayMessage(Component.translatable("message.fatemagecraft.code_depleted", getName(stack))
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            setStoredOd(stack, storedOd(stack) - upkeep);
        }
        activeTick(stack, level, player, slot);
    }

    @Override public boolean isFoil(ItemStack stack) { return isActive(stack) || super.isFoil(stack); }

    @Override public boolean isBarVisible(ItemStack stack) {
        return capacity > 0 ? storedOd(stack) > 0 : super.isBarVisible(stack);
    }
    @Override public int getBarWidth(ItemStack stack) {
        return capacity > 0 ? Math.max(1, Math.round(13f * saturation(stack))) : super.getBarWidth(stack);
    }
    @Override public int getBarColor(ItemStack stack) {
        return capacity > 0 ? 0x7FE8FF : super.getBarColor(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(descriptionId() + ".desc").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        if (capacity > 0) {
            out.accept(Component.translatable("tooltip.fatemagecraft.stored_od", Mth.floor(storedOd(stack)), Mth.floor(capacity))
                    .withStyle(isSaturated(stack) ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        }
        String mode = modeKey(stack);
        if (mode != null) out.accept(Component.translatable("tooltip.fatemagecraft.mode", Component.translatable(mode)).withStyle(ChatFormatting.GRAY));
        else if (toggleOnSneakUse())
            out.accept(Component.translatable(isActive(stack) ? "tooltip.fatemagecraft.active" : "tooltip.fatemagecraft.dormant")
                    .withStyle(isActive(stack) ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
    }

    protected String descriptionId() {
        return getDescriptionId();
    }
}
