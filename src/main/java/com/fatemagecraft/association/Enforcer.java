package com.fatemagecraft.association;

import com.fatemagecraft.magecraft.craft.GandrEntity;
import com.fatemagecraft.magecraft.craft.Runes;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
 * <p>Enforcers fight with runes as Bazett Fraga McRemitz does ({@link #runeTurn}): a speed rune in the
 * legs, Eihwaz hardening the gloves for a boxer's blows up close, a heel ward against the next blow,
 * Ansuz flame and Ice Thorns at the quarry, and a Healing Rune when badly hurt [gap-fill: the order,
 * timing and strength, all at the Enforcer's {@link #MYSTERY}].
 */
public class Enforcer extends PathfinderMob implements RangedAttackMob, com.geckolib.animatable.GeoEntity {
    public static final int PATIENCE = 2400;
    public static final float MYSTERY = 1.5f;

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");
    public static final int RUNE_EVERY = 100;
    private int idle, runeClock, punchClock;
    private boolean healed;

    public Enforcer(EntityType<? extends Enforcer> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ATTACK_DAMAGE, 4);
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
        ModernTheory.witness(this, com.fatemagecraft.registry.ModMagecraft.GANDR.getId());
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
        LivingEntity target = getTarget();
        idle = target != null && target.isAlive() ? 0 : idle + 1;
        if (idle > PATIENCE) discard();
        if (target == null || !target.isAlive() || !(level() instanceof ServerLevel level)) return;
        if (++runeClock >= RUNE_EVERY) {
            runeClock = 0;
            runeTurn(target);
        }
        // a boxer up close: Eihwaz-hardened fists (MagecraftEvents adds the rune's blow)
        if (--punchClock <= 0 && distanceToSqr(target) < 6.25 && hasLineOfSight(target)) {
            punchClock = 20;
            doHurtTarget(level, target);
        }
    }

    /** Carves the next rune of the fight, as Bazett would. */
    public void runeTurn(LivingEntity target) { healed = runeTurn(this, target, MYSTERY, healed); }

    /** The next rune of {@code self}'s fight (an Enforcer, or Bazett as an NPC Master); returns whether the Healing Rune is spent. */
    public static boolean runeTurn(Mob self, LivingEntity target, float mystery, boolean healed) {
        if (!(self.level() instanceof ServerLevel level)) return healed;
        int ticks = (int) (600 * mystery);
        if (!healed && self.getHealth() < self.getMaxHealth() / 2) {   // the Healing Rune, once
            healed = true;
            Runes.RuneCraft.carve(level, self.position().add(0, 1, 0));
            self.heal(6f * mystery * 2);
        } else if (!self.hasEffect(ModEffects.EIHWAZ)) {   // legs, gloves and heel, carved before closing in
            Runes.RuneCraft.carve(level, self.position().add(0, 0.4, 0));
            self.addEffect(new MobEffectInstance(MobEffects.SPEED, ticks, 1, false, false, true));
            self.addEffect(new MobEffectInstance(ModEffects.EIHWAZ, ticks, 0, false, false, true));
            self.addEffect(new MobEffectInstance(ModEffects.HEEL_WARD, ticks, 0, false, false, true));
        } else if (!self.hasEffect(ModEffects.HEEL_WARD)) {
            Runes.RuneCraft.carve(level, self.position().add(0, 0.1, 0));
            self.addEffect(new MobEffectInstance(ModEffects.HEEL_WARD, ticks, 0, false, false, true));
        } else if (self.distanceToSqr(target) < 16 * 16 && self.hasLineOfSight(target)) {
            Runes.RuneCraft.carve(level, target.getBoundingBox().getCenter());
            DamageSource src = level.damageSources().indirectMagic(self, self);
            boolean ansuz = self.getRandom().nextBoolean();
            ModernTheory.witness(self, (ansuz ? com.fatemagecraft.registry.ModMagecraft.ANSUZ : com.fatemagecraft.registry.ModMagecraft.ICE_THORNS).getId());
            if (ansuz) {   // Ansuz
                MagicFx.sparks(level, target.getBoundingBox().getCenter(), 30, 1, 0.6, 1, 0xFF6A1E);
                target.hurtServer(level, src, 4f * mystery);
                target.igniteForSeconds(4);
            } else {   // Ice Thorns
                MagicFx.shards(level, target.position().add(0, 0.5, 0), 24, 0.25, Runes.IceThorns.ICE_COLOR);
                int t = (int) (60 * mystery);
                target.addEffect(new MobEffectInstance(ModEffects.BOUND, t, 0, false, true, true), self);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, t, 5, false, true, true), self);
                target.hurtServer(level, src, 3f * mystery);
            }
        }
        return healed;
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
