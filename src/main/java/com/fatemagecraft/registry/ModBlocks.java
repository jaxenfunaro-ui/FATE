package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.jewel.MagecraftTableBlock;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    private ModBlocks() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(FateMagecraft.MOD_ID);

    public static final DeferredBlock<DropExperienceBlock> RUBY_ORE = ore("ruby_ore", Blocks.DIAMOND_ORE);
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_RUBY_ORE = ore("deepslate_ruby_ore", Blocks.DEEPSLATE_DIAMOND_ORE);
    public static final DeferredBlock<DropExperienceBlock> SAPPHIRE_ORE = ore("sapphire_ore", Blocks.DIAMOND_ORE);
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_SAPPHIRE_ORE = ore("deepslate_sapphire_ore", Blocks.DEEPSLATE_DIAMOND_ORE);
    public static final DeferredBlock<DropExperienceBlock> JADE_ORE = ore("jade_ore", Blocks.EMERALD_ORE);
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_JADE_ORE = ore("deepslate_jade_ore", Blocks.DEEPSLATE_EMERALD_ORE);
    public static final DeferredBlock<DropExperienceBlock> TOPAZ_ORE = ore("topaz_ore", Blocks.EMERALD_ORE);
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_TOPAZ_ORE = ore("deepslate_topaz_ore", Blocks.DEEPSLATE_EMERALD_ORE);

    public static final DeferredBlock<MagecraftTableBlock> MAGECRAFT_TABLE = BLOCKS.registerBlock("magecraft_table",
            MagecraftTableBlock::new, () -> BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE).lightLevel(s -> 7));

    public static final DeferredBlock<com.fatemagecraft.field.BoundedFieldBlock> BOUNDED_FIELD_STONE = BLOCKS.registerBlock(
            "bounded_field_stone", com.fatemagecraft.field.BoundedFieldBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_STONE_BRICKS).noOcclusion()
                    .lightLevel(s -> s.getValue(com.fatemagecraft.field.BoundedFieldBlock.MODE) == com.fatemagecraft.field.BoundedFieldMode.OFF ? 0 : 6));
    public static final DeferredBlock<com.fatemagecraft.field.WorkshopBlock> WORKSHOP_CORE = BLOCKS.registerBlock(
            "workshop_core", com.fatemagecraft.field.WorkshopBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LODESTONE).noOcclusion().lightLevel(s -> 9));

    private static DeferredBlock<DropExperienceBlock> ore(String name, Block copy) {
        return BLOCKS.registerBlock(name, p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
                () -> BlockBehaviour.Properties.ofFullCopy(copy));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
