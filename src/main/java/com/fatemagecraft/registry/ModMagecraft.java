package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magecraft.craft.JewelBarrier;
import com.fatemagecraft.magecraft.craft.JewelBurst;
import com.fatemagecraft.magecraft.craft.Gandr;
import com.fatemagecraft.magecraft.craft.JewelHealing;
import com.fatemagecraft.magecraft.craft.Projection;
import com.fatemagecraft.magecraft.craft.Reinforcement;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** Custom registry {@code fatemagecraft:magecraft}: every craft in the mod, chanted or jeweled. */
public final class ModMagecraft {
    private ModMagecraft() {}

    public static final ResourceKey<Registry<Magecraft>> KEY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "magecraft"));

    private static final DeferredRegister<Magecraft> CRAFTS = DeferredRegister.create(KEY, FateMagecraft.MOD_ID);
    public static final Registry<Magecraft> REGISTRY = CRAFTS.makeRegistry(b -> {});

    public static final DeferredHolder<Magecraft, JewelBurst> JEWEL_BURST = CRAFTS.register("jewel_burst", JewelBurst::new);
    public static final DeferredHolder<Magecraft, JewelBarrier> JEWEL_BARRIER = CRAFTS.register("jewel_barrier", JewelBarrier::new);
    public static final DeferredHolder<Magecraft, JewelHealing> JEWEL_HEALING = CRAFTS.register("jewel_healing", JewelHealing::new);

    // ---- chanted starter Magecraft (also inscribable into gems) ----
    public static final DeferredHolder<Magecraft, Reinforcement> REINFORCEMENT = CRAFTS.register("reinforcement", Reinforcement::new);
    public static final DeferredHolder<Magecraft, Projection> PROJECTION = CRAFTS.register("projection", Projection::new);
    public static final DeferredHolder<Magecraft, Gandr> GANDR = CRAFTS.register("gandr", Gandr::new);

    public static @Nullable Magecraft get(Identifier id) {
        return REGISTRY.getValue(id);
    }

    public static void register(IEventBus modBus) {
        CRAFTS.register(modBus);
    }
}
