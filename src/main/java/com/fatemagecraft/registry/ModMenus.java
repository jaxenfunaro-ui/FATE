package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.EyeMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    private ModMenus() {}

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, FateMagecraft.MOD_ID);

    /** The eye slot (Phase 8). */
    public static final DeferredHolder<MenuType<?>, MenuType<EyeMenu>> EYES =
            MENUS.register("eyes", () -> new MenuType<>(EyeMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}
