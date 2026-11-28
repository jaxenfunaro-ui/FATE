package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagicCrest;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    private ModDataComponents() {}

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, FateMagecraft.MOD_ID);

    /** The crest carried by a removed Magic Crest item, ready to be grafted onto an heir. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MagicCrest>> MAGIC_CREST =
            COMPONENTS.registerComponentType("magic_crest", b -> b
                    .persistent(MagicCrest.CODEC)
                    .networkSynchronized(MagicCrest.STREAM_CODEC));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
