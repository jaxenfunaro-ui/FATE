package com.fatemagecraft.client;

import com.fatemagecraft.eye.EyeState;
import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.network.EyePayload;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * Mystic Eyes on the client: the key that opens them (sneak to open the eye slot instead), the
 * Eyes button on the inventory screen. Open eyes show on the face
 * (vfx.EyeFaceLayer); what they show their owner is in vfx.EyeVfx.
 */
public final class EyeClient {
    private EyeClient() {}

    /** 魔眼 — open or close your Mystic Eyes; sneak to open the eye slot. */
    public static final KeyMapping TOGGLE_EYES = new KeyMapping("key.fatemagecraft.toggle_eyes", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_B, FateMagecraftClient.CATEGORY);

    public static void onKeys(Minecraft mc) {
        while (TOGGLE_EYES.consumeClick()) {
            if (mc.player == null) continue;
            ClientPacketDistributor.sendToServer(new EyePayload(mc.player.isShiftKeyDown() ? EyePayload.SLOT : EyePayload.TOGGLE));
        }
    }

    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen screen)) return;
        int left = (screen.width - 176) / 2, top = (screen.height - 166) / 2;
        event.addListener(Button.builder(Component.translatable("screen.fatemagecraft.eyes_button"),
                        b -> ClientPacketDistributor.sendToServer(new EyePayload(EyePayload.SLOT)))
                .bounds(left + 52, top + 61, 22, 14)
                .tooltip(Tooltip.create(Component.translatable("screen.fatemagecraft.eyes_button.tip")))
                .build());
    }
}
