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
    /** Bound by the Shroud of Magdalene. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.ShroudBoundEffect> SHROUD_BOUND =
            EFFECTS.register("shroud_bound", com.fatemagecraft.effect.ShroudBoundEffect::new);
    /** Waver's Bounded Field cigar: circles are worked into the land in half the time. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> FIELD_BLEND = EFFECTS.register("field_blend",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0xC8C4BC));
    /** Melvin's tuning: a crest's output raised by 20%. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> CREST_TUNED = EFFECTS.register("crest_tuned",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0xE8D8A0));
    /** Atlas: Thought Acceleration's foresight; the amplifier counts the blows still to be read. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.magecraft.craft.AtlasCrafts.Foresight> THOUGHT_ACCELERATION =
            EFFECTS.register("thought_acceleration", com.fatemagecraft.magecraft.craft.AtlasCrafts.Foresight::new);
    /** Atlas: the mind divided into rooms by Memory Partition. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> MEMORY_PARTITION = EFFECTS.register("memory_partition",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0x7FC8E8));
    /** Prohibition's Taboo: attacks do nothing; circuits stay shut. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> TABOO = EFFECTS.register("taboo",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x5A2A8A));

    // ---- Runes; behaviour in magecraft.craft.Runes ----
    /** Sowilo carved on a foe: flames that ignore fire resistance. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.magecraft.craft.Runes.SowiloBurn> SOWILO =
            EFFECTS.register("sowilo", com.fatemagecraft.magecraft.craft.Runes.SowiloBurn::new);
    /** Eihwaz: fists hardened, as Bazett's gloves. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> EIHWAZ = EFFECTS.register("eihwaz",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0x8A6A3A));
    /** The look-away rune: creatures cannot fix their attention on the bearer. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> LOOK_AWAY = EFFECTS.register("look_away",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0x9A8A6A));
    /** The heel ward: the next blow aimed at the bearer is stopped. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> HEEL_WARD = EFFECTS.register("heel_ward",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0xFF9A3C));
    /** Phantasm Overload (Archaeology): a treasure driven past its limit, its bearer's blows and chants far stronger. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> PHANTASM_OVERLOAD = EFFECTS.register("phantasm_overload",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0xFFD27A));
    /** Turn of Fate (Astromancy): the next blow aimed at the bearer misses. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> TURN_OF_FATE = EFFECTS.register("turn_of_fate",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0xC8D8FF));
    /** Amplified Pain (Witchcraft, Beryl Gut's curse): every hurt is harder. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> AMPLIFIED_PAIN = EFFECTS.register("amplified_pain",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x8A1030));
    /** Curse Return (Witchcraft, Halri Vorzak's way): curses aimed at the bearer turn back on their caster. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> CURSE_RETURN = EFFECTS.register("curse_return",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0xC8B0E8));
    /** The witch's ointment (Witchcraft): gravity down to about a sixth [gap-fill: falls hurt a sixth as much too]. */
    public static final DeferredHolder<MobEffect, MobEffect> WITCH_OINTMENT = EFFECTS.register("witch_ointment",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0x6FA84A)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "witch_ointment"), -5.0 / 6,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "witch_ointment"), -5.0 / 6,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    // ---- Mystic Eyes (Phase 8); behaviour in eye.EyeService / eye.EyeEvents ----
    /** Charm, Illusion, Compulsion: the mob cannot fix its attention on a player. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> BEGUILED = EFFECTS.register("beguiled",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xE0304A));
    /** Binding: crippled by the suggestion; cannot jump. */
    public static final DeferredHolder<MobEffect, MobEffect> BOUND = EFFECTS.register("bound",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x3A8CE8)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath(com.fatemagecraft.FateMagecraft.MOD_ID, "effect.bound"),
                            -1.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** Jinx (Misfortune): the bearer's blows go astray. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> MISFORTUNE = EFFECTS.register("misfortune",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x5A5A2A));
    /** Petrification (Cybele): turning to stone, slower with every stage. */
    public static final DeferredHolder<MobEffect, MobEffect> PETRIFYING = EFFECTS.register("petrifying",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x8A8A8A)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
                            net.minecraft.resources.Identifier.fromNamespaceAndPath(com.fatemagecraft.FateMagecraft.MOD_ID, "effect.petrifying"),
                            -0.2, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** Enchantment: the vampire's hypnosis; the mob serves the magus who looked. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> ENTHRALLED = EFFECTS.register("enthralled",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.NEUTRAL, 0xF2C84A));
    /** An artificial Mystic Eye fought like a foreign organ: slows Od regeneration (CircuitController). */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> EYE_REJECTION = EFFECTS.register("eye_rejection",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x9AD8C0));

    /**
     * A Black Key's wound on a vampire: the Key of Providence calls back the laws it obeyed as a
     * human, "preventing [it] through purification from healing". Stops the Curse of Restoration.
     */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SimpleEffect> PURIFIED = EFFECTS.register("purified",
            () -> new com.fatemagecraft.effect.SimpleEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xCFE8FF));

    /** Innate Time Control (emiya.TimeAlter): accelerated ×(amplifier + 2). */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.emiya.TimeAlter.Accel> TIME_ACCEL =
            EFFECTS.register("time_accel", com.fatemagecraft.emiya.TimeAlter.Accel::new);
    /** Innate Time Control: Triple Stagnate. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.emiya.TimeAlter.Stagnate> TIME_STAGNATE =
            EFFECTS.register("time_stagnate", com.fatemagecraft.emiya.TimeAlter.Stagnate::new);

    /** Soil of Genesis: Nrvnqsr Chaos's cage of chaos mud. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.SoilOfGenesisEffect> SOIL_OF_GENESIS =
            EFFECTS.register("soil_of_genesis", com.fatemagecraft.effect.SoilOfGenesisEffect::new);

    /** Excarnation Rite: crows picking the Key's target apart. */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.effect.ExcarnationEffect> EXCARNATION =
            EFFECTS.register("excarnation", com.fatemagecraft.effect.ExcarnationEffect::new);

    /** All the World's Evils: the tainted Grail's black mud's curse (Grail War step 14). */
    public static final DeferredHolder<MobEffect, com.fatemagecraft.grail.AllTheWorldsEvilsEffect> ALL_THE_WORLDS_EVILS =
            EFFECTS.register("all_the_worlds_evils", com.fatemagecraft.grail.AllTheWorldsEvilsEffect::new);

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }
}
