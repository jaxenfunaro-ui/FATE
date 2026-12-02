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
public class TheDead extends Zombie implements com.geckolib.animatable.GeoEntity {
    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");
    private @Nullable UUID sire;

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<TheDead>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    public TheDead(EntityType<? extends TheDead> type, Level level) {
        super(type, level);
    }

    public @Nullable UUID sire() { return sire; }

    public void setSire(@Nullable UUID sire) { this.sire = sire; }

    /** The Dead Apostle player looking out through this body, if it is serving as a double. */
    private net.minecraft.server.level.@Nullable ServerPlayer rider;

    public net.minecraft.server.level.@Nullable ServerPlayer rider() { return rider; }

    /** Hands this body to its master as a double (its own will is set aside), or gives it back. */
    public void possess(net.minecraft.server.level.@Nullable ServerPlayer master) {
        rider = master;
        for (var flag : java.util.EnumSet.of(net.minecraft.world.entity.ai.goal.Goal.Flag.MOVE,
                net.minecraft.world.entity.ai.goal.Goal.Flag.LOOK, net.minecraft.world.entity.ai.goal.Goal.Flag.JUMP)) {
            if (master != null) goalSelector.disableControlFlag(flag);
            else goalSelector.enableControlFlag(flag);
        }
        if (master != null) {
            targetSelector.disableControlFlag(net.minecraft.world.entity.ai.goal.Goal.Flag.TARGET);
            setTarget(null);
            getNavigation().stop();
        } else targetSelector.enableControlFlag(net.minecraft.world.entity.ai.goal.Goal.Flag.TARGET);
    }

    /** The Dead of Michael Roa make more of his kind from what they kill, and feed him. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, net.minecraft.world.damagesource.DamageSource source) {
        if (entity instanceof Villager && sire != null && level.getEntity(sire) instanceof MichaelRoa roa) roa.tribute(level, entity);
        return super.killedEntity(level, entity, source);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (rider != null) BodyDouble.steer(this, rider);
    }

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
