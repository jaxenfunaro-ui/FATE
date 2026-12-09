package com.fatemagecraft.registry;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.WorkshopBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    private ModBlockEntities() {}

    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, FateMagecraft.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoundedFieldBlockEntity>> BOUNDED_FIELD =
            TYPES.register("bounded_field", () -> new BlockEntityType<>(BoundedFieldBlockEntity::new,
                    ModBlocks.BOUNDED_FIELD_STONE.get(), ModBlocks.JEWEL_BARRIER.get(), ModBlocks.RITUAL_CIRCLE.get(), ModBlocks.BONE_CHALK_CIRCLE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkshopBlockEntity>> WORKSHOP =
            TYPES.register("workshop", () -> new BlockEntityType<>(WorkshopBlockEntity::new, ModBlocks.WORKSHOP_CORE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.fatemagecraft.eye.RitualPedestalBlockEntity>> RITUAL_PEDESTAL =
            TYPES.register("ritual_pedestal", () -> new BlockEntityType<>(com.fatemagecraft.eye.RitualPedestalBlockEntity::new, ModBlocks.RITUAL_PEDESTAL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.fatemagecraft.matou.WormNestBlockEntity>> WORM_NEST =
            TYPES.register("worm_nest", () -> new BlockEntityType<>(com.fatemagecraft.matou.WormNestBlockEntity::new, ModBlocks.WORM_JAR.get(), ModBlocks.WORM_PIT.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.fatemagecraft.matou.WormCocoonBlockEntity>> WORM_COCOON =
            TYPES.register("worm_cocoon", () -> new BlockEntityType<>(com.fatemagecraft.matou.WormCocoonBlockEntity::new, ModBlocks.WORM_COCOON.get(), ModBlocks.GIANT_WORM_COCOON.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.fatemagecraft.matou.SoulWormBlockEntity>> SOUL_WORM =
            TYPES.register("soul_worm", () -> new BlockEntityType<>(com.fatemagecraft.matou.SoulWormBlockEntity::new, ModBlocks.SOUL_WORM.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.fatemagecraft.material.JewelPendulumBlockEntity>> JEWEL_PENDULUM =
            TYPES.register("jewel_pendulum", () -> new BlockEntityType<>(com.fatemagecraft.material.JewelPendulumBlockEntity::new, ModBlocks.JEWEL_PENDULUM.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.fatemagecraft.association.EnergyReactorBlockEntity>> ENERGY_REACTOR =
            TYPES.register("energy_reactor", () -> new BlockEntityType<>(com.fatemagecraft.association.EnergyReactorBlockEntity::new, ModBlocks.ENERGY_REACTOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.fatemagecraft.alchemy.HomunculusTankBlockEntity>> HOMUNCULUS_TANK =
            TYPES.register("homunculus_tank", () -> new BlockEntityType<>(com.fatemagecraft.alchemy.HomunculusTankBlockEntity::new, ModBlocks.HOMUNCULUS_TANK.get()));

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
