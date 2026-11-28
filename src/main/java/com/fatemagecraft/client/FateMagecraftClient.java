package com.fatemagecraft.client;

import com.fatemagecraft.FateMagecraft;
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

    public FateMagecraftClient(IEventBus modBus) {
        modBus.addListener(FateMagecraftClient::registerKeys);
        modBus.addListener(FateMagecraftClient::registerPayloadHandlers);
        modBus.addListener(FateMagecraftClient::registerGuiLayers);
        modBus.addListener(FateMagecraftClient::registerRenderers);
        NeoForge.EVENT_BUS.addListener(FateMagecraftClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(VesselTooltips::onTooltip);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(TOGGLE_CIRCUITS);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BLACK_KEY.get(), ThrownItemRenderer::new);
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

    private static void onClientTick(ClientTickEvent.Post event) {
        while (TOGGLE_CIRCUITS.consumeClick()) {
            if (Minecraft.getInstance().player != null) ClientPacketDistributor.sendToServer(ToggleCircuitsPayload.INSTANCE);
        }
    }
}
