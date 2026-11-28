package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The mod's own particles, each with Blockbench-painted sprites (textures/particle). Coloured
 * ones carry their tint in a {@link ColorParticleOption}; spawn them through {@link com.fatemagecraft.vfx.MagicFx}.
 */
public final class ModParticles {
    private ModParticles() {}

    private static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, FateMagecraft.MOD_ID);

    /** Short-lived bright filament: Magic Circuits lighting up under the skin. Tinted by heat. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> CIRCUIT_SPARK = colored("circuit_spark");
    /** Soft glowing orb of prana: infusion streams, discharges, Reinforcement, Projection. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> PRANA_MOTE = colored("prana_mote");
    /** A faceted fragment of a shattered gem, tinted by the gem. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> GEM_SHARD = colored("gem_shard");
    /** A rune glyph drifting up from a chant or an inscription. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> ARIA_GLYPH = colored("aria_glyph");
    /** A bead of quicksilver from Volumen Hydrargyrum. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MERCURY_DROP = TYPES.register("mercury_drop", () -> new SimpleParticleType(false));
    /** Black-red curse smoke shed by Gandr. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CURSE_SMOKE = TYPES.register("curse_smoke", () -> new SimpleParticleType(false));

    private static DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> colored(String name) {
        return TYPES.register(name, () -> new ParticleType<ColorParticleOption>(false) {
            @Override
            public MapCodec<ColorParticleOption> codec() {
                return ColorParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return ColorParticleOption.streamCodec(this);
            }
        });
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
