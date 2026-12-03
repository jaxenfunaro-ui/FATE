package com.fatemagecraft.matou;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The carriers' second-by-second life, and the pit's implantation. */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class MatouEvents {
    private MatouEvents() {}

    /** Seconds crouched in the pit before the worms go in [gap-fill]. */
    public static final int PIT_SECONDS = 5;
    /** Worms the pit puts in at once [gap-fill]. */
    public static final int PIT_DOSE = 16;
    private static final Map<UUID, Integer> IN_PIT = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        Matou.tick(p);
        pit(p);
    }

    /**
     * The Matou way: a body lowered into the worm pit (crouching on a Worm Pit that holds a full dose)
     * is implanted by its worms, as Sakura and Kariya were.
     */
    public static void pit(ServerPlayer p) {
        BlockPos below = p.blockPosition().below();
        if (!p.isShiftKeyDown() || !p.level().getBlockState(below).is(ModBlocks.WORM_PIT.get())
                || !(p.level().getBlockEntity(below) instanceof WormNestBlockEntity pit) || pit.worms() < PIT_DOSE) {
            IN_PIT.remove(p.getUUID());
            return;
        }
        int secs = IN_PIT.merge(p.getUUID(), 1, Integer::sum);
        if (secs < PIT_SECONDS) return;
        IN_PIT.remove(p.getUUID());
        int took = Matou.implant(p, PIT_DOSE, PIT_DOSE / Matou.NERVE_SHARE);
        for (int i = 0; i < took; i++) pit.takeWorm();
    }
}
