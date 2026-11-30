package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    private ModCreativeTabs() {}

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FateMagecraft.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAGECRAFT = TABS.register("magecraft",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.fatemagecraft.magecraft"))
                    .icon(() -> new ItemStack(ModItems.RUBY.get()))
                    .displayItems((params, out) -> {
                        for (var item : ModItems.all()) out.accept(item.get());
                        for (var item : com.fatemagecraft.projection.ProjectionRegistry.arsenal()) out.accept(item.get());
                        // Pre-charged showcase gems for testing.
                        for (var gem : ModItems.GEMS) {
                            ItemStack full = new ItemStack(gem.get());
                            gem.get().setStoredOd(full, gem.get().grade().capacity());
                            out.accept(full);
                        }
                    })
                    .build());

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
