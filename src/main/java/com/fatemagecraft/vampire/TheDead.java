package com.fatemagecraft.vampire;

import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * The Dead (死者), Rank I of the Dead Apostles' ladder (TYPE-MOON wiki, "Dead Apostle": Growth
 * Process): a victim whose body and soul died when a vampire's blood was put into it, leaving "a
 * mindless Familiar". It serves the vampire that made it (its sire), burns in sunlight, and
 * "should a Dead Apostle be killed then all of its children vampires should die as well"
 * (see {@link VampireEvents}).
 */
public class TheDead extends Zombie {
    private @Nullable UUID sire;

    public TheDead(EntityType<? extends TheDead> type, Level level) {
        super(type, level);
    }

    public @Nullable UUID sire() { return sire; }

    public void setSire(@Nullable UUID sire) { this.sire = sire; }

    /** Never turns on its sire or on the sire's other dead. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !target.getUUID().equals(sire) && !(target instanceof TheDead) && super.canAttack(target);
    }

    // A corpse raised by blood, not a vanilla zombie: no babies, no reinforcements, no drowned or
    // zombie villagers (only a vampire's blood makes more of the Dead).
    @Override public void setBaby(boolean baby) {}
    @Override protected boolean convertsInWater() { return false; }
    @Override protected void handleAttributes(float difficultyModifier, EntitySpawnReason spawnReason) {}
    @Override public boolean convertVillagerToZombieVillager(ServerLevel level, Villager villager) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Sire", UUIDUtil.CODEC, sire);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        sire = input.read("Sire", UUIDUtil.CODEC).orElse(null);
    }
}
