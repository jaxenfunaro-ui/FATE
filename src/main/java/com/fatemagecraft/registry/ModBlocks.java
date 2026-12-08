package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.field.BoundedFieldBlock;
import com.fatemagecraft.field.BoundedFieldMode;
import com.fatemagecraft.field.FieldAnchor;
import com.fatemagecraft.jewel.MagecraftTableBlock;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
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

    /** The Runestone (its id predates the other anchors, so old worlds keep their stones). */
    public static final DeferredBlock<BoundedFieldBlock> BOUNDED_FIELD_STONE = anchor("bounded_field_stone", FieldAnchor.RUNESTONE,
            Shapes.or(Block.box(3, 0, 3, 13, 3, 13), Block.box(4, 3, 4, 12, 5, 12)), Blocks.CHISELED_STONE_BRICKS);
    public static final DeferredBlock<BoundedFieldBlock> JEWEL_BARRIER = anchor("jewel_barrier", FieldAnchor.JEWEL_BARRIER,
            Shapes.or(Block.box(4.5, 0, 4.5, 11.5, 7, 11.5), Block.box(3.5, 7, 3.5, 12.5, 15.75, 12.5)), Blocks.IRON_BLOCK);
    public static final DeferredBlock<BoundedFieldBlock> RITUAL_CIRCLE = anchor("ritual_circle", FieldAnchor.RITUAL_CIRCLE,
            Block.box(0, 0, 0, 16, 1, 16), Blocks.REDSTONE_WIRE);   // drawn on the ground: walk-through, breaks by hand
    public static final DeferredBlock<com.fatemagecraft.field.WorkshopBlock> WORKSHOP_CORE = BLOCKS.registerBlock(
            "workshop_core", com.fatemagecraft.field.WorkshopBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LODESTONE).noOcclusion().lightLevel(s -> 9));

    /** Phase 8: holds a reagent for the Mystic Eye ritual at the Ritual Circle it rings. */
    public static final DeferredBlock<com.fatemagecraft.eye.RitualPedestalBlock> RITUAL_PEDESTAL = BLOCKS.registerBlock(
            "ritual_pedestal", com.fatemagecraft.eye.RitualPedestalBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_DEEPSLATE).noOcclusion());

    /** The summoning circle (Grail War step 3), drawn on the ground: no collision, broken like a carpet. */
    public static final DeferredBlock<com.fatemagecraft.grail.SummoningCircleBlock> SUMMONING_CIRCLE = BLOCKS.registerBlock(
            "summoning_circle", com.fatemagecraft.grail.SummoningCircleBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.CARPET.white()).noCollision().noOcclusion().lightLevel(s -> 7));

    /** The tainted Grail's black mud (Grail War step 14): no item, no drops; it dries away. */
    public static final DeferredBlock<com.fatemagecraft.grail.BlackMudBlock> BLACK_MUD = BLOCKS.registerBlock(
            "black_mud", com.fatemagecraft.grail.BlackMudBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.MUD).noCollision().noOcclusion().noLootTable().replaceable().lightLevel(s -> 6));

    /** The Rail Zeppelin's Mystic Eye Projector, in the main car Rircapello. */
    public static final DeferredBlock<com.fatemagecraft.eye.zeppelin.MysticEyeProjectorBlock> MYSTIC_EYE_PROJECTOR = BLOCKS.registerBlock(
            "mystic_eye_projector", com.fatemagecraft.eye.zeppelin.MysticEyeProjectorBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().lightLevel(s -> 7));

    /** The great swords planted on the hill of swords (a structure prop, no item; see HillSwordBlock). */
    public static final DeferredBlock<com.fatemagecraft.projection.HillSwordBlock> HILL_SWORD = BLOCKS.registerBlock(
            "hill_sword", com.fatemagecraft.projection.HillSwordBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(50f, 1200f).noOcclusion());

    // ---- The Matou (Phase 12): worm breeding ----
    public static final DeferredBlock<com.fatemagecraft.matou.WormNestBlock> WORM_JAR = BLOCKS.registerBlock(
            "worm_jar", p -> new com.fatemagecraft.matou.WormNestBlock(false, p),
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.DECORATED_POT).noOcclusion());
    public static final DeferredBlock<com.fatemagecraft.matou.WormNestBlock> WORM_PIT = BLOCKS.registerBlock(
            "worm_pit", p -> new com.fatemagecraft.matou.WormNestBlock(true, p),
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.MUD));
    public static final DeferredBlock<com.fatemagecraft.matou.WormCocoonBlock> WORM_COCOON = BLOCKS.registerBlock(
            "worm_cocoon", p -> new com.fatemagecraft.matou.WormCocoonBlock(false, p),
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.FROGSPAWN).noOcclusion().strength(0.5f));
    public static final DeferredBlock<com.fatemagecraft.matou.WormCocoonBlock> GIANT_WORM_COCOON = BLOCKS.registerBlock(
            "giant_worm_cocoon", p -> new com.fatemagecraft.matou.WormCocoonBlock(true, p),
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.FROGSPAWN).noOcclusion().strength(1.5f));

    public static final DeferredBlock<com.fatemagecraft.matou.SoulWormBlock> SOUL_WORM = BLOCKS.registerBlock(
            "soul_worm", com.fatemagecraft.matou.SoulWormBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.FROGSPAWN).noOcclusion().noLootTable().strength(0.3f));

    // ---- Materials (Mystic Codes section) ----
    /** Cinnabar, the ore mercury is roasted from [gap-fill: canon names no source for a magus's mercury]. */
    public static final DeferredBlock<DropExperienceBlock> CINNABAR_ORE = ore("cinnabar_ore", Blocks.COPPER_ORE);
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_CINNABAR_ORE = ore("deepslate_cinnabar_ore", Blocks.DEEPSLATE_COPPER_ORE);
    public static final DeferredBlock<BoundedFieldBlock> BONE_CHALK_CIRCLE = anchor("bone_chalk_circle", FieldAnchor.BONE_CHALK_CIRCLE,
            Block.box(0, 0, 0, 16, 1, 16), Blocks.REDSTONE_WIRE);
    /** The bone of the Dragon of Albion, whose corpse is the Spiritual Tomb [gap-fill: its look]. */
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> DRAGON_BONE = BLOCKS.registerBlock(
            "dragon_bone", net.minecraft.world.level.block.RotatedPillarBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.BONE_BLOCK).strength(3f, 9f));

    public static final DeferredBlock<Block> DRAGON_BONE_BRICKS = BLOCKS.registerSimpleBlock("dragon_bone_bricks",
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.BONE_BLOCK).strength(3f, 9f));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> DRAGON_BONE_BRICK_STAIRS = BLOCKS.registerBlock(
            "dragon_bone_brick_stairs", p -> new net.minecraft.world.level.block.StairBlock(DRAGON_BONE_BRICKS.get().defaultBlockState(), p),
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.BONE_BLOCK).strength(3f, 9f));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> DRAGON_BONE_BRICK_SLAB = BLOCKS.registerBlock(
            "dragon_bone_brick_slab", net.minecraft.world.level.block.SlabBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.BONE_BLOCK).strength(3f, 9f));
    /** The Tohsaka jewel pendulum that writes a letter out at its partner, "like a fax". */
    public static final DeferredBlock<com.fatemagecraft.material.JewelPendulumBlock> JEWEL_PENDULUM = BLOCKS.registerBlock(
            "jewel_pendulum", com.fatemagecraft.material.JewelPendulumBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LANTERN).noOcclusion().lightLevel(s -> 0));

    /** One of the El-Melloi Supreme Mystic Code's three Magical Energy Reactors [gap-fill: its look]. */
    public static final DeferredBlock<com.fatemagecraft.association.EnergyReactorBlock> ENERGY_REACTOR = BLOCKS.registerBlock(
            "energy_reactor", com.fatemagecraft.association.EnergyReactorBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().lightLevel(s -> 10));
    /** Alchemy: the Einzbern cultivation tank for homunculi. */
    public static final DeferredBlock<com.fatemagecraft.alchemy.HomunculusTankBlock> HOMUNCULUS_TANK = BLOCKS.registerBlock(
            "homunculus_tank", com.fatemagecraft.alchemy.HomunculusTankBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).strength(2f).lightLevel(s -> 6));
    /** Puppetry: Touko Aozaki's craft, built at a Doll-maker's Bench. */
    public static final DeferredBlock<com.fatemagecraft.alchemy.DollBenchBlock> DOLL_BENCH = BLOCKS.registerBlock(
            "doll_bench", com.fatemagecraft.alchemy.DollBenchBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE));
    public static final DeferredBlock<com.fatemagecraft.alchemy.PuppetBodyBlock> PUPPET_BODY = BLOCKS.registerBlock(
            "puppet_body", com.fatemagecraft.alchemy.PuppetBodyBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion());
    /** Witchcraft: the witch's cauldron, where herbs are brewed into medicines. */
    public static final DeferredBlock<com.fatemagecraft.witchcraft.WitchCauldronBlock> WITCH_CAULDRON = BLOCKS.registerBlock(
            "witch_cauldron", com.fatemagecraft.witchcraft.WitchCauldronBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON));

    private static DeferredBlock<BoundedFieldBlock> anchor(String name, FieldAnchor anchor, VoxelShape shape, Block copy) {
        return BLOCKS.registerBlock(name, p -> new BoundedFieldBlock(anchor, shape, p),
                () -> BlockBehaviour.Properties.ofFullCopy(copy).noOcclusion()
                        .lightLevel(s -> s.getValue(BoundedFieldBlock.MODE) == BoundedFieldMode.OFF ? 0 : 6));
    }

    private static DeferredBlock<DropExperienceBlock> ore(String name, Block copy) {
        return BLOCKS.registerBlock(name, p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
                () -> BlockBehaviour.Properties.ofFullCopy(copy));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
