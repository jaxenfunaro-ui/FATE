package com.fatemagecraft.client;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.grail.CommandSpellPayload;
import com.fatemagecraft.grail.CommandSpells;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** The Holy Grail War on the client: the Command Spell key and the seals beside the hotbar. */
public final class GrailClient {
    private GrailClient() {}

    /** 令呪 — spend a Command Spell. */
    public static final KeyMapping COMMAND_SPELL = new KeyMapping("key.fatemagecraft.command_spell", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYBOARD, InputConstants.KEY_U, FateMagecraftClient.CATEGORY);

    private static final Identifier[] STROKES = {stroke(1), stroke(2), stroke(3)};
    private static final int SIZE = 24;

    private static Identifier stroke(int n) {
        return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/gui/command_spell_" + n + ".png");
    }

    public static void onKeys(Minecraft mc) {
        while (COMMAND_SPELL.consumeClick()) {
            if (mc.player != null) ClientPacketDistributor.sendToServer(new CommandSpellPayload(CommandSpells.Order.PRANA.ordinal()));
        }
    }

    /** The three-part seal right of the hotbar: spent strokes faded to a trace; it throbs when you are in danger. */
    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        int left = CommandSpells.strokes(mc.player);
        if (left <= 0) return;
        int x = g.guiWidth() / 2 + 96, y = g.guiHeight() - SIZE - 1;
        float t = System.currentTimeMillis() % 1_000_000L / 1000f;
        boolean danger = mc.player.getHealth() < mc.player.getMaxHealth() * 0.3f;
        float glow = danger ? 0.55f + 0.45f * Mth.sin(t * 8) : 1f;
        for (int i = 0; i < CommandSpells.MAX; i++) {
            int a = i < left ? Math.round(255 * glow) : 50;   // stroke i is spent last-first
            g.blit(RenderPipelines.GUI_TEXTURED, STROKES[i], x, y, 0f, 0f, SIZE, SIZE, SIZE, SIZE, ARGB.color(a, 0xFFFFFF));
        }
    }
}
