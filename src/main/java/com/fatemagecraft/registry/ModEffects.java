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

    /** Origin Bullet: a wound cut and bound back wrong; it cannot heal. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> SEVERED = EFFECTS.register("severed",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x9A9AA8));
    /** Prohibition's Taboo: attacks do nothing; circuits stay shut. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> TABOO = EFFECTS.register("taboo",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x5A2A8A));

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }
}
