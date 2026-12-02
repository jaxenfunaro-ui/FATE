package com.fatemagecraft.util;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

/** Damage-source tests shared by the mod's damage handlers. */
public final class Damage {
    private Damage() {}

    /**
     * A blow struck by hand or weapon. The mod's spells use {@code indirectMagic(caster, caster)},
     * which also names the caster as the direct entity, so "direct entity == attacker" alone also
     * matches every spell, Thorns and the Zelretch beam.
     */
    public static boolean isMelee(DamageSource source) {
        return source.getEntity() != null && source.getDirectEntity() == source.getEntity()
                && (source.is(DamageTypeTags.IS_PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO));
    }
}
