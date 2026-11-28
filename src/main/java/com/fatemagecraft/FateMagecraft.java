package com.fatemagecraft;

import com.fatemagecraft.network.ModNetwork;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(FateMagecraft.MOD_ID)
public final class FateMagecraft {
    public static final String MOD_ID = "fatemagecraft";

    public FateMagecraft(IEventBus modBus, ModContainer container) {
        ModAttachments.register(modBus);
        ModDataComponents.register(modBus);
        ModItems.register(modBus);
        modBus.addListener(ModNetwork::register);
        modBus.addListener(FateMagecraft::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(ModItems.MAGIC_CREST);
    }
}
