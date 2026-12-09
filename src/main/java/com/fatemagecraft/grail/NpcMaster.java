package com.fatemagecraft.grail;

import com.fatemagecraft.vfx.MagicFx;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;

/**
 * A Master who is no player (Grail War step 12): one of the Fifth War's Masters or a common magus
 * ({@link MasterProfile}), with its Command Spells as a count, its Servant, and its own store of magical
 * energy that supplies it. It keeps behind its Servant in a fight, orders its Noble Phantasm, spends a
 * Command Spell when canon would (the Servant called to its side when the Master is hurt, strengthened when
 * the Servant is near falling), fights with its own means, and runs once its Servant has fallen. Killed, its
 * seals go back to the Grail and its Servant, unanchored, fades. Spawned by {@link NpcMasters#spawn}.
 * <p>Gap-fills: the store and its refilling (a player's Mana and Od stand in the same place), the moments it
 * spends a seal, how far back it keeps, the Noble Phantasm ordered as soon as it is ready and paid for.
 */
public class NpcMaster extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> PROFILE = SynchedEntityData.defineId(NpcMaster.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(NpcMaster.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.run");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.attack");
    /** Blocks it keeps behind its Servant in a fight. */
    public static final double KEEP_BACK = 5;
    /** Ticks between its own attacks, by style. */
    public static final int GANDR_EVERY = 20, KEYS_EVERY = 25, PUNCH_EVERY = 15, RUNE_EVERY = 100;
    public static final float GANDR_COST = 2f, KEY_COST = 1f;

    private final AnimatableInstanceCache geo = GeckoLibUtil.createInstanceCache(this);
    private UUID servant;
    private ServantKind servantKind;
    /** Its Command Spells left. */
    public int seals;
    /** Its store of magical energy, which supplies its Servant. */
    public float prana;
    /** Whether its Servant was ever summoned (a spawn egg's Master summons on its first tick). */
    boolean summoned;
    private int starved, attackClock, runeClock;
    private boolean healed;

    public NpcMaster(EntityType<? extends NpcMaster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 3)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PROFILE, MasterProfile.MAGUS.ordinal());
        builder.define(LOOK, 0);
    }

    public MasterProfile profile() { return MasterProfile.values()[Math.clamp(entityData.get(PROFILE), 0, MasterProfile.values().length - 1)]; }

    /** A common magus's look, 0 to {@link MasterProfile#MAGUS_LOOKS} - 1. */
    public int look() { return entityData.get(LOOK); }

    public UUID servant() { return servant; }

    public ServantKind servantKind() { return servantKind; }

    /** Its Servant became another of itself (Saber blackened by the mud). */
    void servantBecame(ServantKind kind) { if (servantKind != null) servantKind = kind; }

    /** Sets who it is: its health, blow, store and seals from the profile. */
    public void setProfile(MasterProfile p, int look) {
        entityData.set(PROFILE, p.ordinal());
        entityData.set(LOOK, Math.floorMod(look, MasterProfile.MAGUS_LOOKS));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(p.health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(p.damage);
        setHealth(getMaxHealth());
        prana = p.prana;
        seals = p.seals;
        if (p.canon()) setCustomName(net.minecraft.network.chat.Component.translatable("entity.fatemagecraft.npc_master." + p.id()));
        refreshDimensions();
    }

    /** Its Servant, if it stands in this level. */
    public ServantEntity servantEntity() {
        return servant != null && level().getEntity(servant) instanceof ServantEntity s && s.isAlive() ? s : null;
    }

    /** Takes {@code kind} as its Servant: the hero materializes beside it, bound to it. */
    public ServantEntity summon(ServantKind kind) {
        if (!(level() instanceof ServerLevel level)) return null;
        ServantEntity s = com.fatemagecraft.registry.ModEntities.SERVANT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (s == null) return null;
        s.bind(kind, getUUID());
        Vec3 at = position().add(getLookAngle().multiply(1.5, 0, 1.5));
        s.snapTo(at.x, getY(), at.z, getYRot(), 0);
        level.addFreshEntity(s);
        servant = s.getUUID();
        servantKind = kind;
        summoned = true;
        MagicFx.shockwave(level, s.position().add(0, 0.1, 0), 3f, kind.color);
        MagicFx.glyphs(level, s.position().add(0, 0.5, 0), 40, 1.2, kind.color);
        level.playSound(null, s, SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.HOSTILE, 1f, 0.7f);
        if (kind == ServantKind.MEDEA) {   // Caster's own: Sasaki Kojirou at the gate where her Master stands
            ServantEntity k = com.fatemagecraft.registry.ModEntities.SERVANT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (k != null) {
                k.bind(ServantKind.SASAKI_KOJIROU, getUUID());
                k.holdFor(getUUID(), blockPosition());
                k.snapTo(getX() - 1.5, getY(), getZ(), getYRot(), 0);
                level.addFreshEntity(k);
            }
        }
        return s;
    }

    /** Pays {@code cost} from its store, all or nothing. */
    boolean pay(float cost) {
        if (prana < cost) return false;
        prana -= cost;
        return true;
    }

    /** Its Servant fell or was taken: no Master now, its seals go back to the Grail, and it runs. */
    void lostServant() {
        servant = null;
        servantKind = null;
        if (level() instanceof ServerLevel sl) CommandSpells.reclaim(sl, seals);
        seals = 0;
    }

    /** One Command Spell, glowing on its hand. */
    private boolean spendSeal() {
        if (seals <= 0 || !(level() instanceof ServerLevel sl)) return false;
        seals--;
        Vec3 hand = position().add(0, 0.9, 0);
        MagicFx.shockwave(sl, hand, 1.4f, CommandSpells.SEAL);
        MagicFx.sparks(sl, hand, 24, 0.1, 0.1, 0.1, CommandSpells.SEAL);
        sl.playSound(null, this, SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.HOSTILE, 1f, 0.5f);
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Flee());
        goalSelector.addGoal(2, new KeepBehind());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (target instanceof ServantEntity s && s.master().map(getUUID()::equals).orElse(false)) return false;
        return super.canAttack(target);
    }

    public void play(String anim) {
        try {
            triggerAnim("action", anim);
        } catch (UnsupportedOperationException headless) {
            // shortcut: the game-test server's mock players cannot take GeckoLib's payload; nobody is watching there
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
        play("attack");
        return super.doHurtTarget(level, target);
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        return super.getDefaultDimensions(pose).scale(profile().scale);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PROFILE.equals(key)) refreshDimensions();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!summoned) NpcMasters.summonFor(this);
        fight(level);
        if (tickCount % 20 == 0) second(level);
    }

    /** One second: the store refills, the Servant is paid for, seals and Noble Phantasm as the fight calls. Public for tests. */
    public void second(ServerLevel level) {
        MasterProfile p = profile();
        prana = Math.min(p.prana, prana + p.regen);
        ServantEntity s = servantEntity();
        if (s == null) {
            if (servant != null && level.getEntity(servant) == null && tickCount > 100) lostServant();   // gone from the world
            return;
        }
        if (pay(s.kind().upkeep())) starved = 0;
        else {
            s.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1, false, false, true));
            if (++starved >= Servants.STARVE_SECONDS) { Servants.returnToThrone(s); lostServant(); return; }
        }
        LivingEntity foe = s.getTarget();
        if (foe == null) return;
        // Command Spells, as canon Masters spent them: the Servant to the Master's side, or strengthened
        if (getHealth() < getMaxHealth() / 2 && s.distanceToSqr(this) > 16 && getLastHurtByMob() != null && spendSeal()) {
            s.teleportTo(getX(), getY(), getZ());
            s.setTarget(getLastHurtByMob());
            MagicFx.glyphs(level, s.position().add(0, 1, 0), 18, 0.5, CommandSpells.SEAL);
        } else if (s.getHealth() < s.getMaxHealth() * 0.3f && !s.hasEffect(MobEffects.STRENGTH) && spendSeal()) {
            s.addEffect(new MobEffectInstance(MobEffects.STRENGTH, Servants.STRENGTHEN_TICKS, 1));
            s.addEffect(new MobEffectInstance(MobEffects.SPEED, Servants.STRENGTHEN_TICKS, 1));
            s.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, Servants.STRENGTHEN_TICKS, 0));
            MagicFx.glyphs(level, s.position().add(0, 1, 0), 18, 0.5, CommandSpells.SEAL);
        }
        orderNoblePhantasm(s, foe);
    }

    /** The Master orders the true name released at the Servant's foe, if it is ready and the store can pay. Public for tests. */
    public boolean orderNoblePhantasm(ServantEntity s, LivingEntity foe) {
        NoblePhantasm np = NoblePhantasm.primary(s.kind());
        if (np == null || np.cost <= 0 || level().getGameTime() < s.npReady || !s.hasLineOfSight(foe) || !pay(np.cost)) return false;
        Vec3 dir = foe.getBoundingBox().getCenter().subtract(s.getEyePosition());
        s.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.getEyePosition().add(dir));
        s.play("noble_phantasm");
        np.release(s, dir, Servants.side(this));
        s.npReady = level().getGameTime() + Servants.NP_COOLDOWN;
        return true;
    }

    /** Its own means in a fight: at its own foe, or its Servant's. */
    private void fight(ServerLevel level) {
        if (--attackClock > 0) return;
        LivingEntity foe = getTarget();
        ServantEntity s = servantEntity();
        if ((foe == null || !foe.isAlive()) && s != null) foe = s.getTarget();
        if (foe == null || !foe.isAlive() || !canAttack(foe) || !hasLineOfSight(foe)) return;
        double d2 = distanceToSqr(foe);
        getLookControl().setLookAt(foe);
        switch (profile().style) {
            case GANDR -> {
                if (d2 > 20 * 20 || !pay(GANDR_COST)) return;
                var bolt = new com.fatemagecraft.magecraft.craft.GandrEntity(level, this, profile() == MasterProfile.RIN ? 3f : 1.5f);
                bolt.shoot(foe.getX() - getX(), foe.getY(0.6) - bolt.getY(), foe.getZ() - getZ(), 1.8f, 2f);
                level.addFreshEntity(bolt);
                play("attack");
                playSound(SoundEvents.EVOKER_CAST_SPELL, 0.8f, 1.6f);
                attackClock = GANDR_EVERY;
            }
            case BLACK_KEYS -> {
                if (d2 < 6.25) { doHurtTarget(level, foe); attackClock = PUNCH_EVERY; return; }   // Bajiquan up close
                if (d2 > 16 * 16 || !pay(KEY_COST)) return;
                var key = new com.fatemagecraft.mysticcode.BlackKeyEntity(level, this, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BLACK_KEY.get()));
                key.shoot(foe.getX() - getX(), foe.getY(0.6) - key.getY(), foe.getZ() - getZ(), 2.4f, 2f);
                level.addFreshEntity(key);
                play("attack");
                playSound(SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.6f);
                attackClock = KEYS_EVERY;
            }
            case RUNES -> {
                if (--runeClock <= 0) { healed = com.fatemagecraft.association.Enforcer.runeTurn(this, foe, 1.5f, healed); runeClock = RUNE_EVERY / PUNCH_EVERY; }
                if (d2 < 6.25) doHurtTarget(level, foe);
                attackClock = PUNCH_EVERY;
            }
            case FISTS -> {
                if (d2 < 6.25) { doHurtTarget(level, foe); attackClock = PUNCH_EVERY; }
            }
            case NONE -> {}
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel sl)) return;
        CommandSpells.reclaim(sl, seals);   // a Master slain: the seals go back to the Grail, the Servant fades unanchored
        seals = 0;
        MagicFx.motes(sl, position().add(0, 1, 0), 20, 0.4, 0.05, CommandSpells.SEAL);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("profile", profile().id());
        output.putInt("look", look());
        if (servant != null) output.putString("servant", servant.toString());
        if (servantKind != null) output.putString("servant_kind", servantKind.name());
        output.putInt("seals", seals);
        output.putFloat("prana", prana);
        output.putBoolean("summoned", summoned);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        MasterProfile p = MasterProfile.byId(input.getStringOr("profile", "magus"));
        boolean fresh = input.getStringOr("servant_kind", "").isEmpty() && !input.getBooleanOr("summoned", false);
        if (fresh) setProfile(p, input.getIntOr("look", getRandom().nextInt(MasterProfile.MAGUS_LOOKS)));   // /summon with {profile:"rin"}
        else {
            entityData.set(PROFILE, p.ordinal());
            entityData.set(LOOK, input.getIntOr("look", 0));
            seals = input.getIntOr("seals", 0);
            prana = input.getFloatOr("prana", p.prana);
        }
        String s = input.getStringOr("servant", "");
        servant = s.isEmpty() ? null : UUID.fromString(s);
        String k = input.getStringOr("servant_kind", "");
        servantKind = k.isEmpty() ? null : ServantKind.valueOf(k);
        summoned = input.getBooleanOr("summoned", false);
    }

    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.DifficultyInstance difficulty,
                                                                  net.minecraft.world.entity.EntitySpawnReason reason, net.minecraft.world.entity.SpawnGroupData data) {
        setProfile(NpcMasters.pick(getRandom()), getRandom().nextInt(MasterProfile.MAGUS_LOOKS));   // a spawn egg: canon rare, magi common
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    // ---- animation ----------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<NpcMaster>("main", 4,
                test -> test.setAndContinue(!test.isMoving() ? IDLE : getDeltaMovement().horizontalDistanceSqr() > 0.02 ? RUN : WALK)));
        controllers.add(new AnimationController<NpcMaster>("action", 0, test -> com.geckolib.animation.object.PlayState.STOP)
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geo; }

    // ---- goals --------------------------------------------------------------------------------

    /** Its Servant fighting: it keeps behind it, away from the foe. */
    final class KeepBehind extends Goal {
        private Vec3 spot;

        KeepBehind() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override
        public boolean canUse() {
            ServantEntity s = servantEntity();
            if (s == null || s.getTarget() == null || s.gate() != null) return false;
            Vec3 away = s.position().subtract(s.getTarget().position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) return false;
            spot = s.position().add(away.normalize().scale(KEEP_BACK));
            return distanceToSqr(spot) > 4;
        }

        @Override public boolean canContinueToUse() { return !getNavigation().isDone() && canUse(); }

        @Override public void start() { getNavigation().moveTo(spot.x, spot.y, spot.z, 1.1); }
    }

    /** No Servant, and something hurts it: it runs. */
    final class Flee extends Goal {
        private Vec3 to;

        Flee() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override
        public boolean canUse() {
            if (!summoned || servantEntity() != null) return false;
            LivingEntity threat = getLastHurtByMob() != null ? getLastHurtByMob() : getTarget();
            if (threat == null || !threat.isAlive() || distanceToSqr(threat) > 24 * 24) return false;
            to = DefaultRandomPos.getPosAway(NpcMaster.this, 16, 7, threat.position());
            return to != null;
        }

        @Override public boolean canContinueToUse() { return !getNavigation().isDone(); }

        @Override public void start() { getNavigation().moveTo(to.x, to.y, to.z, 1.4); }
    }
}
