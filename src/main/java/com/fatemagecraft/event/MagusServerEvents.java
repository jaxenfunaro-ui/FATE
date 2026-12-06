package com.fatemagecraft.event;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.command.MagusCommand;
import com.fatemagecraft.item.MagicCrestItem;
import com.fatemagecraft.jewel.OdInfusion;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.craft.Gandr;
import com.fatemagecraft.magus.MagusAwakening;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.circuit.CircuitController;
import com.fatemagecraft.magus.energy.ManaDensity;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class MagusServerEvents {
    private MagusServerEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MagusData data = ModAttachments.get(player);
        if (!com.fatemagecraft.network.ModNetwork.canAct(player)) {
            // Dead (until respawn) or spectating: nothing keeps working. Close the circuits, which
            // also drops the chant, and the queued Gandr bolts.
            if (data.isChanting()) com.fatemagecraft.magecraft.AriaChant.cancel(player, data, "message.fatemagecraft.chant_cancelled");
            if (data.circuitsActive()) CircuitController.setActive(player, data, false);
            if (data.gandrShots() > 0) data.queueGandr(0, 0f);
            MagusSync.tick(player, data);
            return;
        }
        CircuitController.tick(player, data);
        OdInfusion.tick(player, data);
        AriaChant.tick(player, data);
        Gandr.tickBurst(player, data);
        if (player.tickCount % 20 == 0) MagecraftEvents.maintainInventory(player);
        MagusSync.tick(player, data);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened()) {
            MagusAwakening.awaken(data, player.getRandom());
            com.fatemagecraft.eye.EyeService.rollInborn(player);   // one magus in twenty is born with Mystic Eyes
        }
        else MagusAwakening.grantStarterCrafts(data); // older saves pick up newly added starter crafts
        data.resetTransient();
        MagusSync.sendNow(player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) MagusSync.sendNow(player);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) MagusSync.sendNow(player);
    }

    /**
     * After death the new body starts with closed circuits and a full Od pool. LOWEST, so it runs
     * after NeoForge copies the attachment (same priority otherwise, order between mods unspecified).
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;
        MagusData data = ModAttachments.get(event.getEntity());
        data.resetTransient();
        data.setOd(data.odMax());
        data.setMana(0);
    }

    /**
     * The Magic Crest is a physical organ grafted onto the body; on death it is left behind as an
     * item for an heir to inherit. With keepInventory it stays with the player instead.
     */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
        MagusData data = ModAttachments.get(player);
        data.crest().ifPresent(crest -> {
            var item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), MagicCrestItem.of(crest, player));
            item.setDefaultPickUpDelay();
            event.getDrops().add(item);
            data.setCrest(null);
        });
    }

    /** People-Clearing fields: nothing outside can fix its attention on someone inside. */
    @SubscribeEvent
    public static void onChangeTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        var target = event.getNewAboutToBeSetTarget();
        if (target == null || event.getEntity().level().isClientSide()) return;
        if (com.fatemagecraft.field.BoundedFieldBlockEntity.concealed(event.getEntity().level(), target.position(), event.getEntity().position())
                || com.fatemagecraft.magecraft.craft.Runes.LookAway.unnoticed(target))   // the look-away rune
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        com.fatemagecraft.field.WorkshopService.forget(event.getEntity());
    }

    /** Bazett's Rune of Resurrection: before the Crest, Avalon or a Puppet Body have their turn. */
    @SubscribeEvent
    public static void onResurrection(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (com.fatemagecraft.magecraft.craft.Runes.Resurrection.rise(player)) event.setCanceled(true);
    }

    /** The Magic Crest keeps a heavily injured bearer alive while it has prana to burn. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOW)
    public static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (com.fatemagecraft.lineage.LineageService.tryPreserve(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        MagusCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ManaDensity.clearCache();
        com.fatemagecraft.field.FieldRegistry.clear();
        com.fatemagecraft.field.WorkshopService.clear();
    }
}
