package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.effect.ShadowPinnedEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    private ModEffects() {}

    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, FateMagecraft.MOD_ID);

    public static final DeferredHolder<MobEffect, ShadowPinnedEffect> SHADOW_PINNED =
            EFFECTS.register("shadow_pinned", ShadowPinnedEffect::new);

    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.CrestRejectionEffect> CREST_REJECTION =
            EFFECTS.register("crest_rejection", com.fatemagecraft.effect.CrestRejectionEffect::new);

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }
}
