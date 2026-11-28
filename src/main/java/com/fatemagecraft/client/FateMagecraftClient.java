package com.fatemagecraft.client;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.network.ChantPayload;
import com.fatemagecraft.network.MagusSyncPayload;
import com.fatemagecraft.network.ToggleCircuitsPayload;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import com.fatemagecraft.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@Mod(value = FateMagecraft.MOD_ID, dist = Dist.CLIENT)
public final class FateMagecraftClient {

    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "magecraft"));

    /** 回路起動 — open/close Magic Circuits. */
    public static final KeyMapping TOGGLE_CIRCUITS = new KeyMapping(
            "key.fatemagecraft.toggle_circuits", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_V, CATEGORY);

    /** 詠唱 — start the selected chant, or cancel it. */
    public static final KeyMapping CHANT = new KeyMapping(
            "key.fatemagecraft.chant", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_G, CATEGORY);
    public static final KeyMapping NEXT_CRAFT = new KeyMapping(
            "key.fatemagecraft.next_craft", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_H, CATEGORY);
    public static final KeyMapping NEXT_ARIA = new KeyMapping(
            "key.fatemagecraft.next_aria", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_J, CATEGORY);

    public FateMagecraftClient(IEventBus modBus) {
        modBus.addListener(FateMagecraftClient::registerKeys);
        modBus.addListener(FateMagecraftClient::registerPayloadHandlers);
        modBus.addListener(FateMagecraftClient::registerGuiLayers);
        modBus.addListener(FateMagecraftClient::registerRenderers);
        NeoForge.EVENT_BUS.addListener(FateMagecraftClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(VesselTooltips::onTooltip);
        com.fatemagecraft.client.dev.ScreenshotTour.register();
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(TOGGLE_CIRCUITS);
        event.register(CHANT);
        event.register(NEXT_CRAFT);
        event.register(NEXT_ARIA);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BLACK_KEY.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.GANDR.get(), ThrownItemRenderer::new);
    }

    private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(MagusSyncPayload.TYPE, FateMagecraftClient::handleSync);
    }

    private static void handleSync(MagusSyncPayload payload, IPayloadContext ctx) {
        var player = Minecraft.getInstance().player;
        if (player != null) ModAttachments.get(player).copyFrom(payload.data());
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.EFFECTS,
                Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "magus_hud"), MagusHud::render);
    }

    /**
     * Your own circuit glow, drawn locally and only when the camera is outside your head; in first
     * person the cloud would sit on the camera and cover the view. The server sends it to others.
     */
    private static void ownCircuitParticles(Minecraft mc) {
        var player = mc.player;
        if (mc.level == null || mc.isPaused() || player.tickCount % 4 != 0 || mc.options.getCameraType().isFirstPerson()) return;
        var data = ModAttachments.get(player);
        if (!data.isAwakened() || !data.circuitsActive()) return;
        var dust = com.fatemagecraft.magus.circuit.CircuitController.circuitDust(data);
        var rnd = player.getRandom();
        for (int i = 0; i < com.fatemagecraft.magus.circuit.CircuitController.circuitParticleCount(data); i++) {
            mc.level.addParticle(dust, player.getX() + rnd.nextGaussian() * 0.22, player.getY(0.55) + rnd.nextGaussian() * 0.45,
                    player.getZ() + rnd.nextGaussian() * 0.22, 0, 0, 0);
        }
        if (rnd.nextInt(6) == 0) {
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.7), player.getZ(), 0, 0.05, 0);
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        boolean inGame = Minecraft.getInstance().player != null;
        if (inGame) ownCircuitParticles(Minecraft.getInstance());
        while (TOGGLE_CIRCUITS.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(ToggleCircuitsPayload.INSTANCE);
        }
        while (CHANT.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(new ChantPayload(ChantPayload.Action.TOGGLE));
        }
        while (NEXT_CRAFT.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(new ChantPayload(ChantPayload.Action.NEXT_CRAFT));
        }
        while (NEXT_ARIA.consumeClick()) {
            if (inGame) ClientPacketDistributor.sendToServer(new ChantPayload(ChantPayload.Action.NEXT_ARIA));
        }
    }
}
