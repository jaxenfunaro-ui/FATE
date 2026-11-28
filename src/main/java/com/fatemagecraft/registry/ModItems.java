package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.item.MagicCrestItem;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private ModItems() {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FateMagecraft.MOD_ID);

    public static final DeferredItem<MagicCrestItem> MAGIC_CREST = ITEMS.registerItem("magic_crest",
            MagicCrestItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
