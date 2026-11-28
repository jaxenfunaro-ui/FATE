package com.fatemagecraft.magecraft;

import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Everything a chanted craft needs when its Aria completes.
 *
 * @param aria    the chant that was sung (its full tier, even if a Magic Crest shortened it)
 * @param mystery Aria multiplier × circuit quality: the craft's potency scale
 * @param paid    prana actually drawn by {@link com.fatemagecraft.magus.energy.PranaService}
 */
public record CastContext(ServerPlayer caster, ServerLevel level, MagusData data, AriaTier aria,
                          float mystery, float paid) {

    /** The situation before paying, used to price crafts whose cost depends on the target. */
    public record Preview(ServerPlayer caster, MagusData data, AriaTier aria) {}

    public static float mystery(MagusData data, AriaTier aria) {
        return aria.mysteryMultiplier() * data.mysteryMultiplier();
    }
}
