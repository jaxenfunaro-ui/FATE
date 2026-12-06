package com.fatemagecraft.grail;

import com.fatemagecraft.registry.ModAttachments;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * A Servant: "Spirits made into special familiars of the highest rank ... bound to the Master" (TYPE-MOON wiki
 * "Servant"). One entity type for all seven; its {@link ServantKind} sets its parameters and its skin. It follows
 * its Master, fights what the Master fights or what strikes the Master, and turns the Master's magecraft aside
 * by its Magic Resistance. The contract, spirit form and upkeep live in {@link Servants}.
 */
public class ServantEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ServantEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.run");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.attack");
    private static final RawAnimation NOBLE_PHANTASM = RawAnimation.begin().thenPlay("animation.noble_phantasm");
    /** Ticks a Servant with no Master to supply it lasts, before Independent Action [gap-fill]. */
    public static final int MASTERLESS_TICKS = 60 * 20;

    private final AnimatableInstanceCache geo = GeckoLibUtil.createInstanceCache(this);
    private UUID master;
    private int masterless;
    /**
     * Held by a Caster, not by its Master's own contract: Medea is the Master of a Servant she summoned
     * (Sasaki Kojirou) or took with Rule Breaker. It answers to her Master's side and lasts while her Master
     * holds her. Gap-fill: her Master's contract with her stands in for her own with it.
     */
    boolean held;
    /** The gate a Servant is bound to (Kojirou, summoned with Ryuudou Temple's mountain gate); null if none. */
    net.minecraft.core.BlockPos gate;
    /** How far from its gate a bound Servant may go [gap-fill]. */
    public static final double GATE_RADIUS = 8;
    /** Game times when its Noble Phantasm and its own move in a fight ({@link Servants#combatTick}) are ready again. */
    public long npReady, airReady;

    public ServantEntity(EntityType<? extends ServantEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, 0);
    }

    public ServantKind kind() { return ServantKind.values()[Math.clamp(entityData.get(KIND), 0, ServantKind.values().length - 1)]; }

    public Optional<UUID> master() { return Optional.ofNullable(master); }

    /** Binds this body to a kind and a Master, its parameters set from the kind. */
    public void bind(ServantKind kind, UUID masterId) {
        entityData.set(KIND, kind.ordinal());
        master = masterId;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind.speed());
        getAttribute(Attributes.ARMOR).setBaseValue(kind.armor());
        setHealth(getMaxHealth());
    }

    public ServerPlayer masterPlayer() {
        return master != null && level() instanceof ServerLevel sl ? sl.getServer().getPlayerList().getPlayer(master) : null;
    }

    /** Whether the Master's contract still names this body (or, held by a Caster, still names her). */
    boolean contracted() {
        ServerPlayer m = masterPlayer();
        if (m == null) return false;
        ServantBond b = m.getData(ModAttachments.SERVANT);
        return held ? b.kind().map(ServantKind.MEDEA::equals).orElse(false) : b.body().map(getUUID()::equals).orElse(false);
    }

    public boolean held() { return held; }

    public net.minecraft.core.BlockPos gate() { return gate; }

    /** Held by the Caster of {@code casterMaster}'s side, bound to {@code gate} if not null. */
    void holdFor(UUID casterMaster, net.minecraft.core.BlockPos gate) {
        master = casterMaster;
        held = casterMaster != null;
        this.gate = gate;
        masterless = 0;
        setTarget(null);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(4, new FollowMaster());
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new DefendMaster());
        targetSelector.addGoal(2, new HurtByTargetGoal(this));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (master != null && target.getUUID().equals(master)) return false;
        if (target instanceof ServantEntity s && master != null && master.equals(s.master)) return false;
        ServerPlayer m = masterPlayer();
        if (m != null && level().getGameTime() < m.getData(ModAttachments.SERVANT).standDown()) return false;
        return super.canAttack(target);
    }

    /** Plays one of its action animations ("attack", "noble_phantasm") for those watching. */
    public void play(String anim) {
        try {
            triggerAnim("action", anim);
        } catch (UnsupportedOperationException headless) {
            // shortcut: the game-test server's mock players cannot take GeckoLib's payload; nobody is watching there
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        play("attack");
        return super.doHurtTarget(level, target);
    }

    /**
     * Magic Resistance turns aside that share of magecraft. Cú Chulainn's Protection from Arrows (B) turns
     * aside anything thrown or shot, Noble Phantasms too, but not what explodes where it lands (wiki).
     * Gap-fill: he turns them aside even unseen (canon: he read Hassan's dirks from the dark by sound and intent).
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (kind() == ServantKind.CU_CHULAINN && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && !source.is(DamageTypeTags.IS_EXPLOSION)) {
            com.fatemagecraft.vfx.MagicFx.sparks(level, source.getDirectEntity().position(), 10, 0.2, 0.2, 0.2, 0xD8E0F0);
            level.playSound(null, this, net.minecraft.sounds.SoundEvents.SHIELD_BLOCK.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1.3f);
            return false;
        }
        if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypeTags.WITCH_RESISTANT_TO))
            amount *= 1 - kind().magicResistance();
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) return;
        if (tickCount % 5 == 0) Servants.combatTick(this);
        if (tickCount % 20 != 0) return;
        if (gate != null && distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(gate)) > GATE_RADIUS * GATE_RADIUS) {
            teleportTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5);   // he cannot leave the gate
            setTarget(null);
        }
        if (contracted()) { masterless = 0; return; }
        // No Master to supply it: it lasts a while, Independent Action longer, then returns to the Throne.
        masterless += 20;
        Rank ia = kind().skill("independent_action");
        int limit = ia == null ? MASTERLESS_TICKS : Math.round(MASTERLESS_TICKS * 2 * ia.value());
        if (masterless >= limit) Servants.returnToThrone(this);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel) Servants.fallen(this);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("kind", entityData.get(KIND));
        if (master != null) output.putString("master", master.toString());
        output.putInt("masterless", masterless);
        output.putBoolean("held", held);
        if (gate != null) output.putLong("gate", gate.asLong());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(KIND, input.getIntOr("kind", 0));
        String m = input.getStringOr("master", "");
        master = m.isEmpty() ? null : UUID.fromString(m);
        masterless = input.getIntOr("masterless", 0);
        held = input.getBooleanOr("held", false);
        long g = input.getLongOr("gate", Long.MIN_VALUE);
        gate = g == Long.MIN_VALUE ? null : net.minecraft.core.BlockPos.of(g);
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    // ---- animation ----------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<ServantEntity>("main", 4,
                test -> test.setAndContinue(!test.isMoving() ? IDLE : getDeltaMovement().horizontalDistanceSqr() > 0.02 ? RUN : WALK)));
        controllers.add(new AnimationController<ServantEntity>("action", 0, test -> com.geckolib.animation.object.PlayState.STOP)
                .triggerableAnim("attack", ATTACK).triggerableAnim("noble_phantasm", NOBLE_PHANTASM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geo; }

    // ---- goals --------------------------------------------------------------------------------

    /** Keeps near the Master; too far, and it is simply beside them again. */
    final class FollowMaster extends Goal {
        FollowMaster() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override
        public boolean canUse() {
            ServerPlayer m = masterPlayer();
            return m != null && gate == null && getTarget() == null && m.level() == level() && distanceToSqr(m) > 36;
        }

        @Override
        public void tick() {
            ServerPlayer m = masterPlayer();
            if (m == null) return;
            if (distanceToSqr(m) > 24 * 24) teleportTo(m.getX(), m.getY(), m.getZ());
            else getNavigation().moveTo(m, 1.1);
        }
    }

    /** Strikes whatever strikes the Master, or whatever the Master strikes. */
    final class DefendMaster extends TargetGoal {
        private LivingEntity found;

        DefendMaster() {
            super(ServantEntity.this, false);
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            ServerPlayer m = masterPlayer();
            if (m == null) return false;
            LivingEntity hit = m.getLastHurtByMob() != null ? m.getLastHurtByMob() : m.getLastHurtMob();
            found = hit != null && hit.isAlive() && hit != ServantEntity.this && ServantEntity.this.canAttack(hit) ? hit : null;
            return found != null;
        }

        @Override
        public void start() {
            mob.setTarget(found);
            super.start();
        }
    }
}
