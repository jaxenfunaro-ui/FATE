package com.fatemagecraft.vampire;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;

/**
 * Ghoul (食屍鬼, Shokushiki), Rank II: a victim whose body could not completely die. It has "mental
 * capacities pretty much equivalent to that of a savage beast" and "must devour other corpses to
 * reconstruct [its] own degenerated flesh" (TYPE-MOON wiki, "Dead Apostle": Shokushiki). So it is
 * faster and stronger than the Dead and mends itself on what it kills. Still bound to its sire.
 */
public class Ghoul extends TheDead {
    public static final float DEVOUR_HEAL = 8f;

    public Ghoul(EntityType<? extends Ghoul> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 5);
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        heal(DEVOUR_HEAL);
        return super.killedEntity(level, entity, source);
    }
}
