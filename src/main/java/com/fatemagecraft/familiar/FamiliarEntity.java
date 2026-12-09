package com.fatemagecraft.familiar;

import com.fatemagecraft.vfx.MagicFx;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A familiar bound to its master (see {@link FamiliarKind} for the canon of each). Every second it
 * draws {@link FamiliarKind#upkeep} Od from its master; unfed, unowned or abandoned it unravels.
 *
 * <p>Orders ({@link Order}): FOLLOW stays near the master and, for guards, defends them; STAY holds
 * position; SCOUT flies out to the point the master looked at and keeps watch there. Fliers steer
 * directly through the air; walkers path on the ground.
 *
 * <p>Drawn by GeckoLib: each kind's rig and keyframed animations were built in Blockbench
 * (tools/blockbench/<kind>_rig.bbmodel); birds idle with folded wings and fly with beating ones, the
 * worm writhes and slithers, Trimmau stands with folded hands and walks.
 */
public class FamiliarEntity extends PathfinderMob implements GeoEntity {
    public enum Order { FOLLOW, STAY, SCOUT }

    private static final EntityDataAccessor<String> OWNER = SynchedEntityData.defineId(FamiliarEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ORDER = SynchedEntityData.defineId(FamiliarEntity.class, EntityDataSerializers.INT);
    /** Trimmau worn as armour: rides the master, unseen. */
    private static final EntityDataAccessor<Boolean> WORN = SynchedEntityData.defineId(FamiliarEntity.class, EntityDataSerializers.BOOLEAN);

    public static final double FOLLOW_DISTANCE = 4, LEASH = 48, GUARD_RADIUS = 16, SCOUT_RANGE = 64;

    private final FamiliarKind kind;
    private Vec3 post = Vec3.ZERO;
    private int age;
    private int attackCooldown;
    private @Nullable LivingEntity prey;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.fly");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("animation.move");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");

    public FamiliarEntity(EntityType<? extends FamiliarEntity> type, Level level) {
        super(type, level);
        this.kind = FamiliarTypes.kindOf(type);
        this.setNoGravity(kind.flying);
        this.setPersistenceRequired();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<FamiliarEntity>("main", 4, test -> {
            boolean moving = test.isMoving();
            return test.setAndContinue(switch (kind) {
                case CREST_WORM, GIANT_WORM -> moving ? MOVE : IDLE;
                case TRIMMAU, COMBAT_PUPPET, EYE_AUTOMATON, ETHER_CAT -> moving ? WALK : IDLE;
                default -> moving || !onGround() ? FLY : IDLE;
            });
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    public static AttributeSupplier.Builder attributes(FamiliarKind kind) {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.MOVEMENT_SPEED, kind == FamiliarKind.CREST_WORM ? 0.28 : kind == FamiliarKind.GIANT_WORM ? 0.25
                        : kind == FamiliarKind.ETHER_CAT ? 0.42 : 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, kind == FamiliarKind.GIANT_WORM ? 0.8 : 0)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, switch (kind) {
                    case TRIMMAU -> 6.0;
                    case COMBAT_PUPPET -> 5.0;
                    case ETHER_CAT -> 6.0;
                    case GIANT_WORM -> 8.0;
                    case BLADE_WING_WORM -> 4.0;
                    case WIRE_EAGLE -> 5.0;
                    case STORCH_RITTER -> 2.0;
                    case CREST_WORM -> 1.5;
                    default -> 1.0;
                })
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, "");
        builder.define(ORDER, Order.FOLLOW.ordinal());
        builder.define(WORN, false);
    }

    // ---- ownership and orders ---------------------------------------------------------------

    public FamiliarKind kind() { return kind; }

    public @Nullable UUID ownerId() {
        String s = entityData.get(OWNER);
        return s.isEmpty() ? null : UUID.fromString(s);
    }

    public void setOwner(Player owner) {
        entityData.set(OWNER, owner.getUUID().toString());
    }

    public boolean isOwnedBy(Player p) {
        return p.getUUID().equals(ownerId());
    }

    public @Nullable Player owner() {
        UUID id = ownerId();
        return id == null ? null : level().getPlayerByUUID(id);
    }

    public Order order() {
        return Order.values()[Math.floorMod(entityData.get(ORDER), Order.values().length)];
    }

    public void setOrder(Order order, Vec3 post) {
        entityData.set(ORDER, order.ordinal());
        this.post = post;
    }

    public boolean isWorn() { return entityData.get(WORN); }

    public void setWorn(boolean worn) {
        entityData.set(WORN, worn);
        setInvisible(worn);
    }

    public int age() { return age; }

    /** The Ether Clump cat's mode (see {@link com.fatemagecraft.alchemy.ProjectionMachineItem}). */
    private com.fatemagecraft.alchemy.ProjectionMachineItem.Mode catMode = com.fatemagecraft.alchemy.ProjectionMachineItem.Mode.RUN;
    public com.fatemagecraft.alchemy.ProjectionMachineItem.Mode catMode() { return catMode; }
    public void setCatMode(com.fatemagecraft.alchemy.ProjectionMachineItem.Mode mode) { catMode = mode; prey = null; }

    // ---- life ---------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl) || !isAlive()) return;   // dying: die() already dropped what it carried
        age++;
        if (attackCooldown > 0) attackCooldown--;
        Player owner = owner();
        if (nest && owner == null) { nestTick(sl); return; }
        if (kind.temporary() && age > kind.lifetime) { unravel(sl, false); return; }
        if (owner == null || !owner.isAlive() || owner.level() != level() || distanceToSqr(owner) > LEASH * LEASH * 4) {
            // A worn Trimmau steps off first: worn, she has no physics and would fall through the world.
            if (isWorn()) takeOff();
            // A familiar cannot live without its master's prana for long.
            if (age % 20 == 0 && ++starve > 10) unravel(sl, true);
            return;
        }
        if (age % 20 == 0 && kind.upkeep > 0 && owner instanceof ServerPlayer sp && !FamiliarService.feed(sp, this)) {
            unravel(sl, true);
            return;
        }
        starve = 0;
        if (kind == FamiliarKind.ETHER_CAT && age % 20 == 0 && !com.fatemagecraft.alchemy.ProjectionMachineItem.tickCat(sl, this, owner)) return;
        if (isWorn()) {
            setPos(owner.position());
            setDeltaMovement(Vec3.ZERO);
            if (owner instanceof ServerPlayer sp && age % 20 == 0) {
                sp.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 1, true, false, true));
            }
            return;
        }
        if (kind.fights() && age % 10 == 0) prey = pickPrey(sl, owner);
        if (prey != null && (!prey.isAlive() || prey.distanceToSqr(this) > GUARD_RADIUS * GUARD_RADIUS * 4)) prey = null;
        if (kind == FamiliarKind.TRIMMAU && age % 60 == 0) FamiliarService.track(sl, this, owner);
        move(owner);
        if (prey != null) attack(sl, prey);
    }

    private int starve;
    /** A worm of the Matou pit: masterless, it lives off the pit and keeps to it (see {@link #makeNest}). */
    private boolean nest;
    /** How far a pit worm strays from its spot. */
    public static final int NEST_RADIUS = 4;

    /**
     * Makes this a worm of the Matou house's pit, living there with no master (a gap-fill: canon's
     * pit swarms with Zouken's worms, and Zouken is left out). It crawls about its spot and bites
     * back only at whoever strikes it, so the pit's implantation can still be borne.
     */
    public void makeNest(Vec3 home) {
        nest = true;
        setOrder(Order.STAY, home);
        setPersistenceRequired();
    }

    public boolean nest() {
        return nest;
    }

    private void nestTick(ServerLevel sl) {
        LivingEntity foe = getLastHurtByMob();
        prey = foe != null && foe.isAlive() && foe.distanceToSqr(post) < NEST_RADIUS * NEST_RADIUS * 9 ? foe : null;
        double a = getId() * 1.3 + age * 0.01;
        Vec3 goal = prey != null ? prey.position().add(0, prey.getBbHeight() * 0.5, 0)
                : post.add(Math.cos(a) * NEST_RADIUS * 0.6, kind.flying ? 2 : 0, Math.sin(a) * NEST_RADIUS * 0.6);
        if (kind.flying) steer(goal);
        else if (distanceToSqr(goal) > 2.5) getNavigation().moveTo(goal.x, goal.y, goal.z, prey != null ? 1.3 : 0.6);
        if (prey != null) attack(sl, prey);
    }

    /**
     * The master's attacker, then the master's target, then (told to stay in the master's Workshop)
     * an uninvited intruder there, then the nearest monster near the master. Public for tests.
     */
    public @Nullable LivingEntity pickPrey(ServerLevel sl, Player owner) {
        if (order() == Order.SCOUT && kind != FamiliarKind.STORCH_RITTER) return null;
        if (kind == FamiliarKind.ETHER_CAT && catMode == com.fatemagecraft.alchemy.ProjectionMachineItem.Mode.SPOIL) return null;
        LivingEntity t = owner.getLastHurtByMob();
        if (valid(t, owner)) return t;
        t = owner.getLastHurtMob();
        if (valid(t, owner) && owner.tickCount - owner.getLastHurtMobTimestamp() < 200) return t;
        if (kind.temporary() && prey != null && prey.isAlive()) return prey;
        if (order() == Order.STAY) {
            t = com.fatemagecraft.field.WorkshopService.intruderNear(sl, owner.getUUID(), postBlock(), position(), GUARD_RADIUS);
            if (t != null) return t;
        }
        LivingEntity best = null;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(owner.blockPosition()).inflate(GUARD_RADIUS),
                e -> e instanceof Enemy && valid(e, owner))) {
            if (best == null || e.distanceToSqr(this) < best.distanceToSqr(this)) best = e;
        }
        return best;
    }

    private boolean valid(@Nullable LivingEntity t, Player owner) {
        return t != null && t.isAlive() && t != owner && !(t instanceof FamiliarEntity f && owner.getUUID().equals(f.ownerId()))
                && t.distanceToSqr(owner) < GUARD_RADIUS * GUARD_RADIUS * 2;
    }

    private void move(Player owner) {
        Vec3 goal;
        if (prey != null && kind == FamiliarKind.EYE_AUTOMATON && distanceToSqr(prey) < 64 && hasLineOfSight(prey)) {
            goal = position();   // close enough to gaze: it keeps its distance
        } else if (prey != null) {
            goal = kind == FamiliarKind.ZAHRE ? prey.position().add(0, 3, 0) : prey.position().add(0, prey.getBbHeight() * 0.5, 0);
        } else switch (order()) {
            case STAY -> goal = post;
            case SCOUT -> goal = post.add(0, kind.flying ? 6 : 0, 0);
            default -> {
                double a = (getId() % 7) * 0.9 + age * 0.02;
                goal = owner.position().add(Math.cos(a) * 2.5, kind.flying ? 2.6 : 0, Math.sin(a) * 2.5);
            }
        }
        if (kind.flying) steer(goal);
        else if (distanceToSqr(goal) > 2.5) getNavigation().moveTo(goal.x, goal.y, goal.z, prey != null ? 1.3 : 1.1);
        else getNavigation().stop();
        // Too far behind: catch up the way a familiar does, through its master's connection.
        if (order() == Order.FOLLOW && prey == null && distanceToSqr(owner) > LEASH * LEASH) {
            teleportTo(owner.getX(), owner.getY() + (kind.flying ? 2 : 0), owner.getZ());
        }
    }

    private void steer(Vec3 goal) {
        Vec3 d = goal.subtract(position());
        double dist = d.length();
        double speed = switch (kind) {
            case JADE_BIRD, ZAHRE, STORCH_RITTER -> 0.7;
            case WIRE_EAGLE -> 0.8;
            default -> 0.55;
        };
        Vec3 want = dist < 0.5 ? Vec3.ZERO : d.scale(Math.min(speed, dist * 0.25) / dist);
        Vec3 v = getDeltaMovement().scale(0.75).add(want.scale(0.25));
        setDeltaMovement(v);
        if (v.horizontalDistanceSqr() > 1e-3) {
            float yaw = (float) (Math.atan2(v.z, v.x) * 180 / Math.PI) - 90f;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
    }

    private void attack(ServerLevel sl, LivingEntity target) {
        if (attackCooldown > 0) return;
        double reach = kind == FamiliarKind.ZAHRE ? 14 : kind == FamiliarKind.EYE_AUTOMATON ? com.fatemagecraft.eye.EyeService.RANGE
                : kind == FamiliarKind.TRIMMAU ? 4 : 1.8 + getBbWidth();
        // melee reach counts from the target's body, so a flier hovering over its prey can still strike
        double d2 = kind == FamiliarKind.ZAHRE || kind == FamiliarKind.EYE_AUTOMATON ? distanceToSqr(target)
                : target.getBoundingBox().distanceToSqr(getBoundingBox().getCenter());
        if (d2 > reach * reach) return;
        switch (kind) {
            case ZAHRE -> {
                // "the Ibis that shoots bullets": small blasts of magical energy.
                attackCooldown = 25;
                Vec3 from = position().add(0, getBbHeight() * 0.5, 0);
                MagicFx.stream(sl, MagicFx.mote(0xF0F4FF), from, target.getBoundingBox().getCenter(), 3);
                target.hurtServer(sl, sl.damageSources().indirectMagic(this, owner()), 3f);
                sl.playSound(null, this, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.NEUTRAL, 0.8f, 1.8f);
            }
            case STORCH_RITTER -> {
                // pursue and restrain
                attackCooldown = 30;
                doHurtTarget(sl, target);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2, false, false, true));
            }
            case WIRE_EAGLE -> {
                // attack, and immobilise with the wire
                attackCooldown = 20;
                doHurtTarget(sl, target);
                target.addEffect(new MobEffectInstance(com.fatemagecraft.registry.ModEffects.SHADOW_PINNED, 30, 0, false, false, true));
                MagicFx.sparks(sl, target.getBoundingBox().getCenter(), 8, 0.3, 0.4, 0.3, 0xD8D8E0);
            }
            case CREST_WORM -> {
                // Absorption: the bite drains what it touches into the master.
                attackCooldown = 20;
                float before = target.getHealth();
                doHurtTarget(sl, target);
                if (owner() instanceof ServerPlayer sp) FamiliarService.absorb(sp, target, Math.max(0, before - target.getHealth()));
            }
            case BLADE_WING_WORM -> {
                // wings like blades, cutting as it passes
                attackCooldown = 15;
                doHurtTarget(sl, target);
                MagicFx.sparks(sl, target.getBoundingBox().getCenter(), 6, 0.3, 0.3, 0.3, kind.color);
            }
            case GIANT_WORM -> {
                // a car-sized body: it crushes and throws [gap-fill]
                attackCooldown = 30;
                doHurtTarget(sl, target);
                com.fatemagecraft.magecraft.craft.SignatureCraft.shove(target, position(), 1.0, 0.4);
                MagicFx.curse(sl, target.position(), 10, 0.5, 0.02);
            }
            case TRIMMAU -> {
                // quicksilver blades, as the Volumen's whip
                attackCooldown = 18;
                doHurtTarget(sl, target);
                MagicFx.mercury(sl, target.getBoundingBox().getCenter(), 10, 0.25, 0.1);
            }
            case ETHER_CAT -> {
                // Run: quick claws; Devour: it closes over its prey [gap-fill]
                boolean devour = catMode == com.fatemagecraft.alchemy.ProjectionMachineItem.Mode.DEVOUR;
                attackCooldown = devour ? 30 : 12;
                doHurtTarget(sl, target);
                if (devour) {
                    target.hurtServer(sl, sl.damageSources().indirectMagic(this, owner()), 6f);
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2, false, false, true));
                    MagicFx.curse(sl, target.position().add(0, target.getBbHeight() * 0.5, 0), 10, 0.4, 0.02);
                }
            }
            case COMBAT_PUPPET -> {
                attackCooldown = 20;
                doHurtTarget(sl, target);
            }
            case EYE_AUTOMATON -> {
                // one second of its eye's gaze, if it can see its prey
                attackCooldown = 20;
                if (hasLineOfSight(target)) com.fatemagecraft.alchemy.Puppetry.gaze(sl, this, target);
            }
            default -> {}
        }
    }

    private boolean volumenDropped;

    private void dropVolumenOnce(ServerLevel sl) {
        if (volumenDropped) return;
        volumenDropped = true;
        FamiliarService.dropVolumen(sl, this);
    }

    private void unravel(ServerLevel sl, boolean starved) {
        MagicFx.motes(sl, position().add(0, getBbHeight() * 0.5, 0), 12, 0.3, 0.05, kind.color);
        if (starved && owner() instanceof ServerPlayer sp) FamiliarService.lost(sp, this);
        if (kind == FamiliarKind.TRIMMAU) dropVolumenOnce(sl);
        discard();
    }

    /** The Ether Clump cat cannot be destroyed while its case is whole: the case takes the blow. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (kind == FamiliarKind.ETHER_CAT && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
            return com.fatemagecraft.alchemy.ProjectionMachineItem.struck(level, this, amount);
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel sl && owner() instanceof ServerPlayer sp) FamiliarService.lost(sp, this);
        if (level() instanceof ServerLevel sl && kind == FamiliarKind.TRIMMAU) dropVolumenOnce(sl);
        if (level() instanceof ServerLevel sl && kind == FamiliarKind.EYE_AUTOMATON) {
            // the puppet breaks, the eye set in it survives
            var eye = getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).copy();
            if (!eye.isEmpty()) spawnAtLocation(sl, eye);
            setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
        }
        super.die(source);
    }

    // ---- physics and persistence ---------------------------------------------------------------

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return !kind.flying && super.causeFallDamage(fallDistance, multiplier, source);
    }

    @Override
    public boolean isPushable() { return !isWorn() && super.isPushable(); }

    @Override
    public boolean removeWhenFarAway(double distSqr) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("owner", entityData.get(OWNER));
        output.putInt("order", entityData.get(ORDER));
        output.putDouble("post_x", post.x);
        output.putDouble("post_y", post.y);
        output.putDouble("post_z", post.z);
        output.putInt("familiar_age", age);
        output.putBoolean("worn", isWorn());
        output.putString("cat_mode", catMode.name());
        output.putBoolean("nest", nest);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(OWNER, input.getStringOr("owner", ""));
        entityData.set(ORDER, input.getIntOr("order", 0));
        post = new Vec3(input.getDoubleOr("post_x", 0), input.getDoubleOr("post_y", 0), input.getDoubleOr("post_z", 0));
        age = input.getIntOr("familiar_age", 0);
        nest = input.getBooleanOr("nest", false);
        catMode = input.getString("cat_mode").map(com.fatemagecraft.alchemy.ProjectionMachineItem.Mode::valueOf)
                .orElse(com.fatemagecraft.alchemy.ProjectionMachineItem.Mode.RUN);
        if (input.getBooleanOr("worn", false)) { setWorn(true); noPhysics = true; setPermanentlyInvulnerable(true); }
    }

    /** Called by the Degen when it is turned back into Zähre, and by summons. */
    public static <T extends FamiliarEntity> T spawn(ServerLevel level, EntityType<T> type, Player owner, Vec3 at) {
        T f = type.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        f.setOwner(owner);
        f.snapTo(at.x, at.y, at.z, owner.getYRot(), 0);
        f.setOrder(Order.FOLLOW, at);
        level.addFreshEntity(f);
        MagicFx.motes(level, at, 14, 0.3, 0.06, f.kind().color);
        return f;
    }

    public BlockPos postBlock() { return BlockPos.containing(post); }

    public @Nullable LivingEntity prey() { return prey; }

    @Override
    public boolean canBeLeashed() { return false; }

    /**
     * The master's empty hand: Zähre becomes the Degen; Trimmau is put on as armour (as Gray wore
     * her against Touko Aozaki). A worn Trimmau steps off again with the familiar order key.
     */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        if (!isOwnedBy(player) || !player.getItemInHand(hand).isEmpty()) return super.mobInteract(player, hand);
        if (!(level() instanceof ServerLevel sl)) return net.minecraft.world.InteractionResult.SUCCESS;
        if (kind == FamiliarKind.CREST_WORM) {
            // the master picks the worm up, to breed or implant it (Phase 12) [gap-fill]
            player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.CREST_WORM.get()));
            discard();
            return net.minecraft.world.InteractionResult.SUCCESS_SERVER;
        }
        if (kind.puppet()) {
            // the puppeteer picks the doll back up [gap-fill]
            player.setItemInHand(hand, com.fatemagecraft.alchemy.Puppetry.asItem(this));
            discard();
            return net.minecraft.world.InteractionResult.SUCCESS_SERVER;
        }
        if (kind == FamiliarKind.ZAHRE) {
            player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.DEGEN.get()));
            MagicFx.sparks(sl, position(), 10, 0.2, 0.2, 0.2, 0xE8E8F0);
            discard();
            return net.minecraft.world.InteractionResult.SUCCESS_SERVER;
        }
        if (kind == FamiliarKind.TRIMMAU) {
            wear(player);
            return net.minecraft.world.InteractionResult.SUCCESS_SERVER;
        }
        return super.mobInteract(player, hand);
    }

    /** Worn, she sits inside her master's hitbox: the wearer's own crosshair (and others' blows) must pass through. */
    @Override public boolean isPickable() { return !isWorn() && super.isPickable(); }
    @Override public boolean canBeHitByProjectile() { return !isWorn() && super.canBeHitByProjectile(); }

    /** Worn: she wraps her master, unseen and untouchable, moving with them. */
    public void wear(Player owner) {
        setWorn(true);
        noPhysics = true;
        setPermanentlyInvulnerable(true);
        setPos(owner.position());
        if (level() instanceof ServerLevel sl) MagicFx.mercury(sl, owner.position().add(0, 1, 0), 20, 0.4, 0.05);
    }

    public void takeOff() {
        setWorn(false);
        noPhysics = false;
        setPermanentlyInvulnerable(false);
        setOrder(Order.FOLLOW, position());
    }
}
