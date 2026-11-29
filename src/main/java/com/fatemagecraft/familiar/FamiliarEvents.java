package com.fatemagecraft.familiar;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Bound animals live on their master's prana, once a second. */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class FamiliarEvents {
    private FamiliarEvents() {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob m) || !(m.level() instanceof ServerLevel sl)) return;
        if ((m.tickCount + m.getId()) % 20 != 0 || !m.hasData(ModAttachments.FAMILIAR_BOND)) return;
        FamiliarBond bond = m.getData(ModAttachments.FAMILIAR_BOND);
        if (bond.bound()) FamiliarService.tickBound(sl, m, bond);
    }
}
