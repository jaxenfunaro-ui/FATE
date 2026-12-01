package com.fatemagecraft.jewel;

import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.OdVessel;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Od infusion (魔力の充填): with circuits open, sneaking while holding an {@link OdVessel} in
 * the main hand slowly pours the magus's own Od into it.
 *
 * <p>The rate is deliberately slow: {@value #BASE_RATE} prana per tick at quality 1.0, ×1.5 when
 * the vessel resonates with the caster's element. A Diamond (1000) takes about 1.7 in-game days of
 * sustained infusion. In practice the limit is the magus's own Od pool, so filling a large stone
 * means coming back to it over several days, as Rin does with her jewels.
 *
 * <p>Infusion stops at {@value #OD_FLOOR_FRACTION} of max Od. The magus can push into exhaustion
 * but cannot drain themselves to death. The vessel is updated every {@value #INTERVAL} ticks to
 * keep item syncing cheap.
 */
public final class OdInfusion {
    private OdInfusion() {}

    public static final float BASE_RATE = 0.025f;
    public static final float RESONANCE_RATE = 1.5f;
    public static final float OD_FLOOR_FRACTION = 0.10f;
    private static final int INTERVAL = 10;

    public static boolean isInfusing(ServerPlayer player, MagusData data) {
        return data.circuitsActive() && player.isShiftKeyDown() && !player.isUsingItem()
                && player.getMainHandItem().getItem() instanceof OdVessel;
    }

    public static void tick(ServerPlayer player, MagusData data) {
        if (player.tickCount % INTERVAL != 0 || !isInfusing(player, data)) return;
        ItemStack stack = player.getMainHandItem();
        OdVessel vessel = (OdVessel) stack.getItem();
        // A stack shares one charge component: filling it would charge every gem for the Od of one.
        if (stack.getCount() > 1) {
            if (player.tickCount % 60 == 0)
                player.sendOverlayMessage(Component.translatable("message.fatemagecraft.one_vessel").withStyle(ChatFormatting.GRAY));
            return;
        }

        float room = vessel.capacity(stack) - vessel.storedOd(stack);
        if (vessel.isSaturated(stack)) return;
        float available = data.od() - data.odMax() * OD_FLOOR_FRACTION;
        if (available <= 0) {
            if (player.tickCount % 60 == 0)
                player.sendOverlayMessage(Component.translatable("message.fatemagecraft.infusion_exhausted").withStyle(ChatFormatting.RED));
            return;
        }

        boolean resonant = vessel.resonatesWith(stack, data);
        float rate = BASE_RATE * data.circuitQuality() * (resonant ? RESONANCE_RATE : 1f) * INTERVAL;
        float amount = Math.min(rate, Math.min(room, available));
        data.setOd(data.od() - amount);
        vessel.setStoredOd(stack, vessel.storedOd(stack) + amount);

        ServerLevel level = player.level();
        int color = vessel.resonance(stack) != null ? vessel.resonance(stack).color() : 0xE0F0FF;
        Vec3 chest = player.position().add(0, player.getBbHeight() * 0.6, 0);
        Vec3 hand = player.getEyePosition().add(player.getViewVector(1f).scale(0.5)).subtract(0, 0.45, 0);
        var dust = MagicFx.mote(color);
        for (int i = 1; i <= 4; i++) {
            Vec3 p = chest.lerp(hand, i / 4.0);
            level.sendParticles(dust, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0);
        }
        if (player.tickCount % 40 == 0)
            level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.25f, 1.6f);

        if (vessel.isSaturated(stack)) {
            level.playSound(null, player, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.0f);
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.vessel_saturated").withStyle(ChatFormatting.GOLD));
        }
    }
}
