package com.fatemagecraft.client.screen;

import com.fatemagecraft.eye.EyeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** The eye slot, on the hopper's frame (the four unused slot wells painted over). */
public class EyeScreen extends AbstractContainerScreen<EyeMenu> {
    private static final Identifier HOPPER = Identifier.withDefaultNamespace("textures/gui/container/hopper.png");

    public EyeScreen(EyeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 133);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = (width - imageWidth) / 2, y = (height - imageHeight) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, HOPPER, x, y, 0f, 0f, imageWidth, imageHeight, 256, 256);
        for (int i = 0; i < 5; i++) {
            if (44 + i * 18 == EyeMenu.EYE_X) continue;
            g.fill(x + 43 + i * 18, y + 19, x + 61 + i * 18, y + 37, 0xFFC6C6C6);
        }
    }
}
