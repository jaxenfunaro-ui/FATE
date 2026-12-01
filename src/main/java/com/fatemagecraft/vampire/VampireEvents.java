package com.fatemagecraft.vampire;

import com.fatemagecraft.FateMagecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.UUID;

@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class VampireEvents {
    private VampireEvents() {}

    /** When a sire dies, the Dead and Ghouls it made crumble with it. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel sl)) return;
        UUID dead = event.getEntity().getUUID();
        // shortcut: only reaches children in loaded chunks; check on chunk load if strays matter.
        for (TheDead child : sl.getEntities(EntityTypeTest.forClass(TheDead.class), d -> dead.equals(d.sire())))
            child.kill(sl);
    }
}
