package com.fatemagecraft.client.screen;

import com.fatemagecraft.grail.CommandSpellPayload;
import com.fatemagecraft.grail.CommandSpells;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The Command Spell key's screen: spirit form (free), or a Command Spell spent on an order or as energy. */
public class ServantOrderScreen extends Screen {
    public ServantOrderScreen() { super(Component.translatable("screen.fatemagecraft.servant_orders")); }

    @Override
    protected void init() {
        int x = width / 2 - 80, y = height / 2 - 108;
        add("spirit", x, y, CommandSpellPayload.TOGGLE_FORM);
        add("release_np", x, y + 24, CommandSpellPayload.RELEASE_NP);
        add("release_second", x, y + 48, CommandSpellPayload.RELEASE_SECOND);
        int i = 3;
        for (CommandSpells.Order o : CommandSpells.Order.values())
            add("order_" + o.name().toLowerCase(java.util.Locale.ROOT), x, y + 24 * i++, o.ordinal());
    }

    private void add(String key, int x, int y, int payload) {
        addRenderableWidget(Button.builder(Component.translatable("screen.fatemagecraft." + key), b -> {
                    ClientPacketDistributor.sendToServer(new CommandSpellPayload(payload));
                    onClose();
                }).bounds(x, y, 160, 20).tooltip(Tooltip.create(Component.translatable("screen.fatemagecraft." + key + ".tip"))).build());
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
