package com.fatemagecraft.vampire;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.UUID;

@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class VampireEvents {
    private VampireEvents() {}

    @SubscribeEvent
    static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) Vampirism.second(p);
    }

    /** Sneak-use the living with an empty hand to drink. */
    @SubscribeEvent
    static void onInteract(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer p && p.isShiftKeyDown() && event.getItemStack().isEmpty()
                && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && event.getTarget() instanceof net.minecraft.world.entity.LivingEntity prey && Vampirism.drink(p, prey)) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS_SERVER);
            event.setCanceled(true);
        }
    }

    /**
     * When a sire dies, the Dead and Ghouls it made crumble with it, and a player it sired is freed
     * (canon has the child kill its parent to become a Dead Apostle; a player outliving a sire
     * slain by someone else is a gap-fill). A Dead Apostle leaves its black blood behind, and what
     * it kills rises.
     */
    /** LOWEST, after the Magic Crest's Preservation (LOW): a death the crest cancels turns no one and kills no child. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel sl)) return;
        UUID dead = event.getEntity().getUUID();
        if (event.getEntity() instanceof DeadApostle apostle) {
            apostle.spawnAtLocation(sl, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BLACK_BLOOD.get()));
            for (ServerPlayer p : sl.players())
                if (Vampirism.state(p).sire().filter(dead::equals).isPresent()) Vampirism.free(p);
        }
        if (event.getEntity() instanceof ServerPlayer victim && event.getSource().getEntity() instanceof DeadApostle killer)
            Vampirism.killedBy(victim, killer);
        // shortcut: only reaches children in loaded chunks; check on chunk load if strays matter.
        for (TheDead child : sl.getEntities(EntityTypeTest.forClass(TheDead.class), d -> dead.equals(d.sire())))
            child.kill(sl);
    }
}
