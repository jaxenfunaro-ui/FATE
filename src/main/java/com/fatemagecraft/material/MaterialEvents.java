package com.fatemagecraft.material;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Gathering the ritual materials: a magus's blood and animal eyeballs. */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class MaterialEvents {
    private MaterialEvents() {}

    /** Chance an animal slain by a magus leaves an eyeball [gap-fill]. */
    public static final float EYEBALL_CHANCE = 0.25f;

    /** Sneak-using a glass bottle with circuits open draws a vial of your blood. */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.GLASS_BOTTLE) || !event.getEntity().isShiftKeyDown()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer p) BloodVialItem.draw(p, stack);
    }

    /**
     * Sisigou's grenades use "animal eyeballs" (TYPE-MOON wiki, Kairi Sisigou); a magus who kills an
     * animal may take one [gap-fill: how it is gathered].
     */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Animal a) || !(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (!ModAttachments.get(p).isAwakened() || a.getRandom().nextFloat() >= EYEBALL_CHANCE) return;
        event.getDrops().add(new ItemEntity(a.level(), a.getX(), a.getY(), a.getZ(), new ItemStack(ModItems.ANIMAL_EYEBALL.get())));
    }
}
