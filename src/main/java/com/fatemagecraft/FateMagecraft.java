package com.fatemagecraft;

import com.fatemagecraft.gametest.ModGameTests;
import com.fatemagecraft.network.ModNetwork;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModCreativeTabs;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.registry.ModParticles;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(FateMagecraft.MOD_ID)
public final class FateMagecraft {
    public static final String MOD_ID = "fatemagecraft";

    public FateMagecraft(IEventBus modBus, ModContainer container) {
        ModAttachments.register(modBus);
        ModDataComponents.register(modBus);
        ModMagecraft.register(modBus);
        ModBlocks.register(modBus);
        com.fatemagecraft.registry.ModBlockEntities.register(modBus);
        ModItems.register(modBus);
        ModEntities.register(modBus);
        com.fatemagecraft.grail.HolyGrailWar.register(modBus);
        com.fatemagecraft.projection.ProjectionRegistry.register(modBus);
        com.fatemagecraft.familiar.FamiliarTypes.register(modBus);
        ModEffects.register(modBus);
        com.fatemagecraft.registry.ModMenus.register(modBus);
        com.fatemagecraft.registry.ModStructures.register(modBus);
        ModParticles.register(modBus);
        ModCreativeTabs.register(modBus);
        ModGameTests.register(modBus);
        com.fatemagecraft.gametest.ProjectionGameTests.register(modBus);
        com.fatemagecraft.gametest.VampireGameTests.register(modBus);
        com.fatemagecraft.gametest.AssociationGameTests.register(modBus);
        com.fatemagecraft.gametest.MatouGameTests.register(modBus);
        com.fatemagecraft.gametest.PlaceGameTests.register(modBus);
        com.fatemagecraft.gametest.MysticCodeGameTests.register(modBus);
        com.fatemagecraft.gametest.AlchemyGameTests.register(modBus);
        com.fatemagecraft.gametest.RuneGameTests.register(modBus);
        com.fatemagecraft.gametest.NecromancyGameTests.register(modBus);
        com.fatemagecraft.gametest.DepartmentGameTests.register(modBus);
        com.fatemagecraft.gametest.WitchcraftGameTests.register(modBus);
        com.fatemagecraft.gametest.EmiyaGameTests.register(modBus);
        com.fatemagecraft.gametest.MagicGameTests.register(modBus);
        com.fatemagecraft.gametest.GrailGameTests.register(modBus);
        com.fatemagecraft.gametest.SpatialGameTests.register(modBus);
        modBus.addListener(ModNetwork::register);
    }
}
