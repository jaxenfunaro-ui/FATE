package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.field.Isolation;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.util.Aim;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Souren Araya's cage: he "subdued Shiki by imprisoning her within a barrier isolated from space" (TYPE-MOON wiki,
 * "Souren Araya"). Shuts the aimed living thing inside a small barrier that nothing crosses either way, so it cannot
 * leave and cannot be hurt from outside, until it fades or Death Perception cuts it (see {@link Isolation}).
 * <p>
 * [gap-fill] The range of {@link #RANGE} blocks and the cost of 30 prana; the cage's radius and duration are in
 * {@link Isolation}. Canon names no Origin or element for it, so any magus who learns it can cast it.
 */
public final class SpatialIsolation extends SignatureCraft {
    /** [gap-fill] How far the caster can reach to shut a target in. */
    public static final double RANGE = 16;

    public SpatialIsolation() {
        super(null, null, 30f, 30f, Target.AIMED);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        if (Aim.trace(caster, RANGE).entity() instanceof LivingEntity target && target.isAlive())
            Isolation.cage(level, target, caster);
    }
}
