package com.fatemagecraft.church;

import com.fatemagecraft.mysticcode.BlackKeyEntity;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vampire.Vampirism;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Ciel (シエル), seventh seat of the Burial Agency (TYPE-MOON wiki): the Agency's Black Key
 * specialist and wielder of the {@link SeventhScriptureItem Seventh Holy Scripture}. In the
 * original Tsukihime she cannot die, so she is never killed here: she yields or withdraws.
 * <ul>
 *   <li><b>Hunt</b>: she comes by night for player Dead Apostles, throwing Black Keys and driving
 *       the Scripture at close range; she withdraws by day or when badly hurt.</li>
 *   <li><b>Duel</b>: a reserve member sends word through a church's priest. Bring her down and she
 *       yields the 7th seat and her Scripture (the user's design; a gap-fill on canon).</li>
 * </ul>
 */
public class Ciel extends PathfinderMob implements RangedAttackMob, com.geckolib.animatable.GeoEntity {
    public static final float YIELD_AT = 0.1f;
    public static final double DRIVE_RANGE = 3.5;
    public static final int DRIVE_COOLDOWN = 60, STAY = 6000;
    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    private @Nullable UUID quarry;
    private boolean duel;
    private int driveCooldown, stay = STAY, leaving = -1;

    public Ciel(EntityType<? extends Ciel> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ARMOR, 10).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.1, 20, 16f));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, true, (e, level) -> isQuarry(e)));
    }

    /** Sent for one player: a duel with a reserve member, or a hunt for a vampire. */
    public void sendFor(ServerPlayer p, boolean duel) {
        quarry = p.getUUID();
        this.duel = duel;
    }

    public boolean duel() { return duel; }

    public @Nullable UUID quarry() { return quarry; }

    /** Her challenger in a duel; otherwise anything vampiric. */
    public boolean isQuarry(LivingEntity e) {
        return duel ? e.getUUID().equals(quarry) : Vampirism.isVampiric(e);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        for (int i = -1; i <= 1; i++) {   // the Keys go three at a time, between her fingers
            BlackKeyEntity key = new BlackKeyEntity(level(), this, new ItemStack(ModItems.BLACK_KEY.get()));
            double dx = target.getX() - getX(), dz = target.getZ() - getZ();
            key.shoot(dx, target.getY(0.6) - key.getY(), dz, 2.6f, 1f + Math.abs(i) * 4f);
            level().addFreshEntity(key);
        }
        playSound(SoundEvents.TRIDENT_THROW.value(), 0.9f, 1.4f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (leaving >= 0) {
            if (leaving-- == 0) depart(sl);
            return;
        }
        if (driveCooldown > 0) driveCooldown--;
        LivingEntity target = getTarget();
        if (target != null && driveCooldown == 0 && distanceTo(target) <= DRIVE_RANGE && hasLineOfSight(target)) {
            SeventhScriptureItem.drive(this, target, target.position().add(0, target.getBbHeight() * 0.5, 0));
            driveCooldown = DRIVE_COOLDOWN;
        }
        ServerPlayer q = quarry == null ? null : sl.getServer().getPlayerList().getPlayer(quarry);
        // one summoned without a quarry (by command) just stays her time out
        boolean over = --stay <= 0 || (quarry != null && (q == null || !q.isAlive() || (!duel && sl.isBrightOutside())));
        if (over) leaving = 0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (leaving >= 0) return false;
        // her vestments, like an Executor's, turn projectiles aside
        float dealt = source.is(DamageTypeTags.IS_PROJECTILE) ? damage * Executor.VESTMENT_PROJECTILE_FACTOR : damage;
        if (getHealth() - dealt > getMaxHealth() * YIELD_AT) return super.hurtServer(level, source, dealt);
        // she cannot die: she yields the duel, or withdraws from the hunt
        setHealth(getMaxHealth() * YIELD_AT);
        if (duel && source.getEntity() instanceof ServerPlayer p && p.getUUID().equals(quarry)) BurialAgency.ceded(p);
        setTarget(null);
        leaving = 40;
        return true;
    }

    private void depart(ServerLevel level) {
        MagicFx.motes(level, position().add(0, 1, 0), 30, 0.5, 0.03, Sacraments.HOLY);
        discard();
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<Ciel>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Quarry", UUIDUtil.CODEC, quarry);
        output.putBoolean("Duel", duel);
        output.putInt("Stay", stay);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        quarry = input.read("Quarry", UUIDUtil.CODEC).orElse(null);
        duel = input.getBooleanOr("Duel", false);
        stay = input.getIntOr("Stay", STAY);
    }
}
