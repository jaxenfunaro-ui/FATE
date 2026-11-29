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
import net.minecraft.world.entity.player.Player;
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
 * Eyes button on the inventory screen, the glow of open eyes on every player in view, and Death
 * Perception's lines of death on whatever its owner looks at.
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

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        long time = level.getGameTime();
        for (Player p : level.players()) {
            EyeState s = p.getData(ModAttachments.EYES);
            if (!s.active() || !(s.eye().getItem() instanceof MysticEyeItem eye)) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            if (time % 2 == 0) glow(level, p, eye.type().rank().color(time));
        }
        EyeState own = mc.player.getData(ModAttachments.EYES);
        if (own.active() && own.eye().getItem() instanceof MysticEyeItem eye && eye.type() == MysticEyeType.DEATH_PERCEPTION
                && time % 3 == 0) deathLines(mc, level);
    }

    /** Two points of light where the eyes are. */
    private static void glow(ClientLevel level, Player p, int rgb) {
        Vec3 look = p.getViewVector(1f);
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        Vec3 eyes = p.getEyePosition().add(look.scale(0.27)).add(0, 0.02, 0);
        DustParticleOptions dust = new DustParticleOptions(rgb, 0.45f);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 at = eyes.add(side.scale(0.11 * s));
            level.addParticle(dust, at.x, at.y, at.z, 0, 0, 0);
        }
    }

    /** The "lines" of death: dark cracks drawn across the creature or block in view. */
    private static void deathLines(Minecraft mc, ClientLevel level) {
        HitResult hit = mc.hitResult;
        AABB box;
        if (hit instanceof EntityHitResult eh) box = eh.getEntity().getBoundingBox();
        else if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK) box = new AABB(bh.getBlockPos()).inflate(0.01);
        else return;
        RandomSource r = level.getRandom();
        DustParticleOptions ink = new DustParticleOptions(0x0A0A18, 0.5f);
        Vec3 a = point(box, r), b = point(box, r);
        for (int i = 0; i <= 10; i++) {
            Vec3 p = a.lerp(b, i / 10.0);
            level.addParticle(ink, p.x, p.y, p.z, 0, 0, 0);
        }
    }

    private static Vec3 point(AABB box, RandomSource r) {
        // a point on the box's surface: pin one axis to a face
        double x = box.minX + r.nextDouble() * box.getXsize(), y = box.minY + r.nextDouble() * box.getYsize(), z = box.minZ + r.nextDouble() * box.getZsize();
        switch (r.nextInt(3)) {
            case 0 -> x = r.nextBoolean() ? box.minX : box.maxX;
            case 1 -> y = r.nextBoolean() ? box.minY : box.maxY;
            default -> z = r.nextBoolean() ? box.minZ : box.maxZ;
        }
        return new Vec3(x, y, z);
    }
}
