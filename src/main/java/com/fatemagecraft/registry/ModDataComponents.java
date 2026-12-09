package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.jewel.JewelCharge;
import com.fatemagecraft.magecraft.craft.Projected;
import com.fatemagecraft.magecraft.craft.Reinforced;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.mysticcode.MysticCodeState;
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

    /** The Workshop a removed Magic Crest carries to its heir. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.fatemagecraft.field.WorkshopService.Heirloom>> CREST_WORKSHOP =
            COMPONENTS.registerComponentType("crest_workshop", b -> b
                    .persistent(com.fatemagecraft.field.WorkshopService.Heirloom.CODEC)
                    .networkSynchronized(com.fatemagecraft.field.WorkshopService.Heirloom.STREAM_CODEC));

    /** Armour carved with runic protections (Runes.RuneArmour). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> RUNE_CARVED =
            COMPONENTS.registerComponentType("rune_carved", b -> b
                    .persistent(net.minecraft.util.Unit.CODEC)
                    .networkSynchronized(net.minecraft.util.Unit.STREAM_CODEC));

    /** Stored prana and inscribed Magecraft on a Magecraft Gem. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<JewelCharge>> JEWEL_CHARGE =
            COMPONENTS.registerComponentType("jewel_charge", b -> b
                    .persistent(JewelCharge.CODEC)
                    .networkSynchronized(JewelCharge.STREAM_CODEC)
                    // Charge ticks up during infusion; don't bob the held gem on every update.
                    .ignoreSwapAnimation());

    /** Stored Od, activation and mode of a Mystic Code. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MysticCodeState>> MYSTIC_CODE =
            COMPONENTS.registerComponentType("mystic_code", b -> b
                    .persistent(MysticCodeState.CODEC)
                    .networkSynchronized(MysticCodeState.STREAM_CODEC)
                    .ignoreSwapAnimation());

    /** The burial rite engraved on a Black Key. Absent on a plain Key. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.fatemagecraft.mysticcode.BurialRite>> BLACK_KEY_RITE =
            COMPONENTS.registerComponentType("black_key_rite", b -> b
                    .persistent(com.fatemagecraft.mysticcode.BurialRite.CODEC)
                    .networkSynchronized(com.fatemagecraft.mysticcode.BurialRite.STREAM_CODEC));

    /** Reinforcement (強化) laid on a weapon, tool or armour piece. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Reinforced>> REINFORCED =
            COMPONENTS.registerComponentType("reinforced", b -> b
                    .persistent(Reinforced.CODEC)
                    .networkSynchronized(Reinforced.STREAM_CODEC));

    /** Marks a Projected / Traced copy and when it fades. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Projected>> PROJECTED =
            COMPONENTS.registerComponentType("projected", b -> b
                    .persistent(Projected.CODEC)
                    .networkSynchronized(Projected.STREAM_CODEC));

    /** What a written grimoire records. Absent on a blank grimoire. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.fatemagecraft.lineage.GrimoireContent>> GRIMOIRE =
            COMPONENTS.registerComponentType("grimoire", b -> b
                    .persistent(com.fatemagecraft.lineage.GrimoireContent.CODEC)
                    .networkSynchronized(com.fatemagecraft.lineage.GrimoireContent.STREAM_CODEC));

    /** A Mystic Eye's bond: the body it is attuned to, and whether it is artificial. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.fatemagecraft.eye.EyeBond>> EYE_BOND =
            COMPONENTS.registerComponentType("eye_bond", b -> b
                    .persistent(com.fatemagecraft.eye.EyeBond.CODEC)
                    .networkSynchronized(com.fatemagecraft.eye.EyeBond.STREAM_CODEC));

    /** The Mystic Eye set into an eye automaton (Puppetry). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.fatemagecraft.eye.MysticEyeType>> AUTOMATON_EYE =
            COMPONENTS.registerComponentType("automaton_eye", b -> b
                    .persistent(com.fatemagecraft.eye.MysticEyeType.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.fromCodec(com.fatemagecraft.eye.MysticEyeType.CODEC)));

    /** Whose puppet body this is (Puppetry): it wakes only for its maker. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.UUID>> PUPPET_OWNER =
            COMPONENTS.registerComponentType("puppet_owner", b -> b
                    .persistent(net.minecraft.core.UUIDUtil.CODEC)
                    .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC));

    /** A Kaleidostick's master (True Magics step 3): only the stick can end the contract. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.UUID>> KALEIDO_MASTER =
            COMPONENTS.registerComponentType("kaleido_master", b -> b
                    .persistent(net.minecraft.core.UUIDUtil.CODEC)
                    .networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC));

    /** When a Noble Phantasm borrowed by Spiritual Evocation is gone (game time; Grail War step 4). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> BORROWED_UNTIL =
            COMPONENTS.registerComponentType("borrowed_until", b -> b
                    .persistent(com.mojang.serialization.Codec.LONG)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
