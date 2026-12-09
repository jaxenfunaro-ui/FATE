package com.fatemagecraft.magus.circuit;

import net.minecraft.world.phys.Vec3;
import com.fatemagecraft.vfx.MagicFx;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.ManaDensity;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Server-side lifecycle of a player's Magic Circuits: opening/closing (回路起動), Od regeneration,
 * Mana intake from the Greater Source, exhaustion, and Circuit Overheat.
 */
public final class CircuitController {
    private CircuitController() {}

    private static final int MANA_SAMPLE_INTERVAL = 20;
    private static final int EFFECT_INTERVAL = 40;

    // =====================================================================================
    // Toggle
    // =====================================================================================

    public static void toggle(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened()) {
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.not_awakened").withStyle(ChatFormatting.GRAY));
            return;
        }
        setActive(player, data, !data.circuitsActive());
    }

    public static void setActive(ServerPlayer player, MagusData data, boolean active) {
        if (data.circuitsActive() == active) return;
        if (active && player.hasEffect(com.fatemagecraft.registry.ModEffects.TABOO)) {
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.taboo_forbids").withStyle(ChatFormatting.DARK_PURPLE));
            return;
        }
        data.setCircuitsActive(active);
        ServerLevel level = player.level();
        if (active) {
            // The "switch" — a metallic click and an electric hum as the circuits turn over.
            level.playSound(null, player, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.9f, 1.6f);
            level.playSound(null, player, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5f, 1.9f);
            MagicFx.sparks(level, player.position().add(0, 1.0, 0), 30, 0.35, 0.6, 0.35, circuitColor(data));
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.circuits_on").withStyle(ChatFormatting.AQUA));
        } else {
            level.playSound(null, player, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5f, 1.7f);
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.circuits_off").withStyle(ChatFormatting.DARK_GRAY));
            if (data.isChanting()) MagicFx.circleStop(player);   // the circle would otherwise spin on for everyone nearby
            data.clearAria();
        }
    }

    // =====================================================================================
    // Tick
    // =====================================================================================

    public static void tick(ServerPlayer player, MagusData data) {
        if (!data.isAwakened() || player.isSpectator()) return;
        ServerLevel level = player.level();
        long time = level.getGameTime();

        if (time % MANA_SAMPLE_INTERVAL == 0) {
            com.fatemagecraft.field.WorkshopService.refresh(player);
            com.fatemagecraft.field.WorkshopService.tickSeizure(player);
            data.setAmbientMana(Math.min(1f, ManaDensity.sample(level, player.blockPosition())
                    + com.fatemagecraft.field.WorkshopService.densityBonus(player)));
        }

        if (data.circuitsActive()) {
            tickActive(player, data, level, time);
        } else {
            data.setCircuitHeat(data.circuitHeat() - MagusBalance.HEAT_DECAY_PER_TICK);
            if (data.mana() > 0) data.setMana(data.mana() - MagusBalance.MANA_LEAK_PER_TICK);
        }

        regenerateOd(player, data);

        if (time % EFFECT_INTERVAL == 0) applyExhaustion(player, data);
    }

    private static void tickActive(ServerPlayer player, MagusData data, ServerLevel level, long time) {
        data.incrementActiveTicks();

        // Draw the Greater Source in through the circuits.
        float intake = data.circuitQuantity() * MagusBalance.MANA_DRAW_PER_CIRCUIT_TICK
                * data.ambientMana() * data.circuitQuality();
        data.setMana(data.mana() + intake);

        // Sustained activation heats the circuits; poorer circuits heat faster.
        float sustain = MagusBalance.HEAT_SUSTAIN_PER_TICK / data.circuitQuality();
        data.setCircuitHeat(data.circuitHeat() + sustain);

        if (time % 4 == 0) emitCircuitParticles(player, data, level);
        if (data.isOverheating() && time % 20 == 0) overheat(player, data, level);
    }

    private static void regenerateOd(ServerPlayer player, MagusData data) {
        if (data.od() >= data.odMax()) return;
        float refill = data.circuitsActive() ? MagusBalance.OD_REFILL_TICKS_ACTIVE : MagusBalance.OD_REFILL_TICKS_IDLE;
        float gain = data.odMax() / refill;
        // Od is refined from the body's own life-force; a starving body cannot produce it.
        if (player.getFoodData().getFoodLevel() <= 0) gain *= 0.1f;
        // A rejecting crest fights the body's circuits for every drop of Od.
        if (player.hasEffect(com.fatemagecraft.registry.ModEffects.CREST_REJECTION)) gain *= 0.4f;
        if (player.hasEffect(com.fatemagecraft.registry.ModEffects.EYE_REJECTION)) gain *= 0.6f;   // a foreign eye, likewise
        gain *= com.fatemagecraft.field.WorkshopService.odRegenMultiplier(player);
        data.setOd(data.od() + gain);
        player.causeFoodExhaustion(MagusBalance.OD_REGEN_FOOD_EXHAUSTION);
    }

    private static void applyExhaustion(ServerPlayer player, MagusData data) {
        float frac = data.odFraction();
        if (frac >= MagusBalance.EXHAUSTION_THRESHOLD) return;
        boolean severe = frac < MagusBalance.SEVERE_EXHAUSTION_THRESHOLD;
        int amp = severe ? 1 : 0;
        int duration = EFFECT_INTERVAL + 20;
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, amp, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, duration, amp, true, false, true));
        if (severe) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, duration, 0, true, false, true));
    }

    /**
     * Circuit Overheat: the circuits burn from the inside. Damage scales with heat; past the
     * backlash threshold the circuits slam shut on their own.
     */
    private static void overheat(ServerPlayer player, MagusData data, ServerLevel level) {
        float over = data.circuitHeat() - MagusBalance.HEAT_OVERHEAT;
        float damage = 1.0f + over / 20f;
        player.hurtServer(level, level.damageSources().magic(), damage);
        Vec3 chest = player.position().add(0, player.getBbHeight() * 0.6, 0);
        MagicFx.sparks(level, chest, 10, 0.25, 0.4, 0.25, 0xFF4020);
        MagicFx.curse(level, chest, 6, 0.2, 0.02);

        if (data.circuitHeat() >= MagusBalance.HEAT_BACKLASH) {
            player.hurtServer(level, level.damageSources().onFire(), 4.0f);
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.backlash").withStyle(ChatFormatting.RED));
            setActive(player, data, false);
        } else {
            player.sendOverlayMessage(Component.translatable("message.fatemagecraft.overheat").withStyle(ChatFormatting.GOLD));
        }
    }

    /**
     * Glowing circuit lines along the body. Colour shifts from emerald toward red as heat rises —
     * the classic image of circuits lighting up beneath the skin.
     */
    private static void emitCircuitParticles(ServerPlayer player, MagusData data, ServerLevel level) {
        int color = circuitColor(data);
        int count = circuitParticleCount(data);
        Vec3 body = player.position().add(0, player.getBbHeight() * 0.55, 0);
        // Other players only: the owner's camera sits inside this cloud in first person, so their
        // client draws its own copy when the camera is behind them (FateMagecraftClient).
        for (ServerPlayer viewer : level.players()) {
            if (viewer == player) continue;
            MagicFx.sparksFor(viewer, body, count, 0.22, 0.45, 0.22, color);
        }
    }

    /**
     * ufotable's circuit cyan, straining to gold and then red-orange as heat rises (the anime shows
     * overloaded circuits burning gold). Shared by the particles and the first-person arm glow.
     */
    public static int circuitColor(MagusData data) {
        return circuitColor(Mth.clamp(data.circuitHeat() / MagusBalance.HEAT_OVERHEAT, 0, 1));
    }

    /** Teal, through gold, to red-orange as {@code heat} (0..1 of overheat) rises. */
    public static int circuitColor(float heat) {
        return heat < 0.6f
                ? ARGB.srgbLerp(heat / 0.6f, 0x36E8F0, 0xFFC447) & 0xFFFFFF
                : ARGB.srgbLerp((heat - 0.6f) / 0.4f, 0xFFC447, 0xFF4A1E) & 0xFFFFFF;
    }

    public static int circuitParticleCount(MagusData data) {
        return 2 + data.circuitQuantity() / 20;
    }
}
