package com.fatemagecraft.association;

import com.fatemagecraft.magecraft.craft.GandrEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * A Sealing Designation Enforcer (TYPE-MOON wiki, "Mage's Association": Enforcer): "magi specialized
 * in hunting down magi marked with Sealing Designations", who mostly "make their living off of
 * non-Designated heretical Magi who have deviated from the norms of the Association". It hunts
 * Philosopher designees and heretic magi, firing Gandr. Gap-fills: its numbers and weapon, and that
 * an Enforcer with no quarry for {@link #PATIENCE} ticks goes home.
 */
public class Enforcer extends PathfinderMob implements RangedAttackMob, com.geckolib.animatable.GeoEntity {
    public static final int PATIENCE = 2400;
    public static final float MYSTERY = 1.5f;

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");
    private int idle;

    public Enforcer(EntityType<? extends Enforcer> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 48);
    }

    /** Whom the Association sends its Enforcers after. */
    public static boolean isQuarry(LivingEntity e, ServerLevel level) {
        return e instanceof HereticMagus || (e instanceof ServerPlayer p && SealingDesignation.designated(p) && !SealingDesignation.hermit(p));
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 30, 16f));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, true, Enforcer::isQuarry));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        GandrEntity bolt = new GandrEntity(level(), this, MYSTERY);
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dy = target.getY(0.6) - bolt.getY();
        bolt.shoot(dx, dy, dz, 1.8f, 2f);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.EVOKER_CAST_SPELL, 0.8f, 1.6f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;
        idle = getTarget() != null && getTarget().isAlive() ? 0 : idle + 1;
        if (idle > PATIENCE) discard();
    }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<Enforcer>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Enforcers now and then carry Fragarach, as Bazett did [gap-fill: the chance]. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (getRandom().nextFloat() < 0.05f) spawnAtLocation(level, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.FRAGARACH.get()));
    }
}
