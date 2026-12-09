package com.fatemagecraft.vampire;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * One of Nrvnqsr Chaos's beasts, loosed from the chaos of his body (TYPE-MOON wiki): "The beasts
 * within him aren't merely controlled by him, but are in fact an extension of his own self". Each
 * carries some of his lives. Slain, it leaves a {@link ChaosPuddle} that crawls home to give them
 * back. Most are black; "the crows are notably blue". The Phantasmal Species "are noted as being
 * harder to kill because they have very few 'parts vulnerable to death'", so they shrug off half of
 * any blow that is not holy. Stats and life counts are a gap-fill.
 */
public class ChaosBeast extends Monster implements com.geckolib.animatable.GeoEntity {
    public enum Kind {
        HOUND("hound", 1, 16, 5, 0.38, false, false, 0.7f, 0.85f),
        WOLF("wolf", 2, 24, 6, 0.36, false, false, 0.8f, 0.95f),
        LEOPARD("leopard", 5, 40, 9, 0.40, false, false, 1.1f, 1.1f),
        CROW("crow", 1, 6, 2, 0.30, true, false, 0.5f, 0.5f),
        UNICORN("unicorn", 30, 120, 14, 0.38, false, true, 1.4f, 2.0f),
        WYRM("wyrm", 40, 140, 12, 0.32, true, true, 1.6f, 1.4f),
        CRAB_SPIDER("crab_spider", 60, 200, 16, 0.28, false, false, 2.6f, 1.6f),
        /** The 999th Beast: what is left of him, condensed into "one ultimate form". */
        BEAST_999("beast_999", 0, 400, 20, 0.45, false, false, 1.5f, 3.2f);

        public final String id;
        public final int lives;
        public final double health, damage, speed;
        public final boolean flies, phantasmal;
        public final float width, height;

        Kind(String id, int lives, double health, double damage, double speed, boolean flies, boolean phantasmal, float width, float height) {
            this.id = id; this.lives = lives; this.health = health; this.damage = damage; this.speed = speed;
            this.flies = flies; this.phantasmal = phantasmal; this.width = width; this.height = height;
        }

        public AttributeSupplier.Builder attributes() {
            AttributeSupplier.Builder b = Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health)
                    .add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.FOLLOW_RANGE, 40);
            if (flies) b.add(Attributes.FLYING_SPEED, speed * 1.6);
            if (this == CRAB_SPIDER || this == BEAST_999) b.add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
            return b;
        }

        public static Kind of(EntityType<?> type) {
            for (Kind k : values()) if (ModEntities.CHAOS_BEASTS.get(k).get() == type) return k;
            return HOUND;
        }
    }

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    private @Nullable UUID owner;
    private int lives;

    public ChaosBeast(EntityType<? extends ChaosBeast> type, Level level) {
        super(type, level);
        Kind k = kind();
        lives = k.lives;
        if (k.flies) {
            moveControl = new FlyingMoveControl(this, 20, true);
            setNoGravity(true);
        }
    }

    public Kind kind() { return Kind.of(getType()); }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return Kind.of(getType()).flies ? new FlyingPathNavigation(this, level) : super.createNavigation(level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    public void bindTo(NrvnqsrChaos master, int carried) {
        owner = master.getUUID();
        lives = carried;
    }

    public @Nullable UUID owner() { return owner; }

    public int lives() { return lives; }

    public @Nullable NrvnqsrChaos master() {
        return owner != null && level() instanceof ServerLevel sl && sl.getEntity(owner) instanceof NrvnqsrChaos n && n.isAlive() ? n : null;
    }

    /** Never against its own chaos. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof NrvnqsrChaos) && !(target instanceof ChaosBeast) && !(target instanceof ChaosPuddle) && super.canAttack(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // a slain beast's lives went into its puddle; dying, it must not rejoin him as well
        if (!(level() instanceof ServerLevel sl) || !isAlive() || tickCount % 10 != 0) return;
        if (owner == null) return;   // summoned on its own: a beast like any other
        NrvnqsrChaos master = master();
        if (master == null) {   // without its source there is nothing to hold its shape
            MagicFx.curse(sl, position().add(0, getBbHeight() * 0.5, 0), 12, 0.4, 0.02);
            discard();
            return;
        }
        if (getTarget() == null && master.getTarget() != null && master.getTarget() != this) setTarget(master.getTarget());
        // idle, it goes back into him
        if (getTarget() == null) {
            if (distanceToSqr(master) < 4) {
                master.absorb(lives, false);
                discard();
            } else getNavigation().moveTo(master, 1.1);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        float dealt = kind().phantasmal && !NrvnqsrChaos.bane(source, this) ? damage * 0.5f : damage;
        return super.hurtServer(level, source, dealt);
    }

    /** Slain, it falls back into chaos, which crawls home unless destroyed on the way. The 999th Beast's lives are spent. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel sl)) return;
        MagicFx.curse(sl, position().add(0, getBbHeight() * 0.5, 0), 20, 0.5, 0.03);
        NrvnqsrChaos master = master();
        if (kind() == Kind.BEAST_999) {
            if (master != null) master.beastFell(this);
            return;
        }
        if (master == null || lives <= 0) return;
        ChaosPuddle puddle = ModEntities.CHAOS_PUDDLE.get().create(sl, EntitySpawnReason.EVENT);
        if (puddle == null) return;
        puddle.snapTo(getX(), getY(), getZ(), 0, 0);
        puddle.carry(master, lives);
        sl.addFreshEntity(puddle);
    }

    @Override protected boolean shouldDropLoot(ServerLevel level) { return false; }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<ChaosBeast>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Owner", UUIDUtil.CODEC, owner);
        output.putInt("Lives", lives);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        lives = input.getIntOr("Lives", kind().lives);
    }
}
