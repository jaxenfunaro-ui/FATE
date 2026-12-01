package com.fatemagecraft.church;

import com.fatemagecraft.mysticcode.BlackKeyEntity;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * An Executor (代行者) of the Holy Church (TYPE-MOON wiki, "Holy Church": Executors): "tasked with
 * annihilating evil Spirits, Demons, magi, Dead Apostles, and other heretical beings ... closer to
 * professional killers rather than Priests". It hunts vampires and, by the user's choice, magi
 * under the Taboo effect; other magi it leaves alone (the Church and the Association are at truce).
 * It throws Black Keys, and its enchanted vestments turn aside projectiles but not blades.
 */
public class Executor extends PathfinderMob implements RangedAttackMob, com.geckolib.animatable.GeoEntity {
    /** What a projectile still does through the vestments. */
    public static final float VESTMENT_PROJECTILE_FACTOR = 0.2f;

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    public Executor(EntityType<? extends Executor> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ARMOR, 8).add(Attributes.FOLLOW_RANGE, 32);
    }

    /** Whom the Church's inquisitors put down on sight. */
    public static boolean isHeretic(LivingEntity e, ServerLevel level) {
        return e.is(ModTags.VAMPIRIC) || e.hasEffect(ModEffects.TABOO)
                || (e instanceof Player p && com.fatemagecraft.vampire.Vampirism.isVampire(p));
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 25, 14f));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, true, Executor::isHeretic));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        BlackKeyEntity key = new BlackKeyEntity(level(), this, new ItemStack(ModItems.BLACK_KEY.get()));
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dy = target.getY(0.6) - key.getY();
        key.shoot(dx, dy, dz, 2.4f, 2f);
        level().addFreshEntity(key);
        playSound(SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.6f);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return super.hurtServer(level, source, source.is(DamageTypeTags.IS_PROJECTILE) ? damage * VESTMENT_PROJECTILE_FACTOR : damage);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<Executor>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
