package com.fatemagecraft.field;

import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.lineage.GrimoireItem;
import com.fatemagecraft.magecraft.craft.RokudouKyoukai;
import com.fatemagecraft.magecraft.craft.Shuku;
import com.fatemagecraft.magecraft.craft.Stillness;
import com.fatemagecraft.matou.Puppets;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.util.Aim;
import com.fatemagecraft.util.Damage;
import com.fatemagecraft.vfx.MagicFx;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Souren Araya (荒耶宗蓮, TYPE-MOON wiki, "Souren Araya"), the magus of the Ogawa Apartment ({@code places.OgawaApartmentPiece}),
 * its boss. His Origin is Stillness and he has thirty Magic Circuits; he has an "incredibly powerful body that is able to
 * punch through concrete and dodge bullets", "a face carved with grief and an unusually robust body".
 * <ul>
 *   <li>He fights with this section's crafts: Rokudou Kyoukai holds whoever closes in ({@link RokudouKyoukai}); a barrier
 *       "isolated from space" shuts a player in ({@link Isolation#cage}); and within his Hounouden Rokujyuyonshou
 *       ({@link Hounouden}) he has "instant teleportation anywhere within his Bounded Field" and Shuku ({@link Shuku}).
 *       Hurt the building's fields and you hurt him ({@link #pain}).</li>
 *   <li>A Śarīra in his left arm resists the Mystic Eyes of Death Perception: a Death Perception blow to that arm does no
 *       more than a plain one. Shiki ended him stabbing "the Line of Death in his left shoulder": a Death Perception blow
 *       there finishes the body at once.</li>
 *   <li>He "switches to a spare Puppet body" when one dies ({@link #die}), as {@code vampire.RoaCycle} wakes Roa in a new
 *       host; once "he doesn't have any more spare bodies", the last death is the end, and only then does he leave his
 *       texts ({@link #dropCustomDeathLoot}).</li>
 * </ul>
 * The building's Workshop is owned by {@link #OWNER}, the one Araya whatever body he wears.
 * <p>
 * [gap-fill] {@link #HEALTH}, {@link #DAMAGE}, {@link #SPEED}, {@link #ARMOR}, the {@link #SPARES} spare bodies, waking at his
 * {@code home} on the top floor, the {@link #DODGE} chance against projectiles, every timing ({@link #CAGE_EVERY},
 * {@link #SHUKU_EVERY}, {@link #TRANSFER_EVERY}) and range ({@link #CAGE_RANGE}, {@link #TRANSFER_MIN}), when Rokudou Kyoukai
 * is raised (a foe within its outer layer and a block), where on him the left arm and shoulder lie ({@link #strike}), and
 * the texts dropping every time from the last body.
 */
public class SourenAraya extends Monster implements GeoEntity {
    /** The Workshop owner the Ogawa Apartment is generated with: Araya himself, not one body. */
    public static final UUID OWNER = UUID.nameUUIDFromBytes("fatemagecraft:souren_araya".getBytes(StandardCharsets.UTF_8));
    public static final String NAME = "Souren Araya";
    /** Canon: thirty Magic Circuits (read by no system; kept for the record). */
    public static final int CIRCUITS = 30;

    /** [gap-fill] A boss's health, a body that punches through concrete, and the speed to dodge bullets. */
    public static final float HEALTH = 160f, DAMAGE = 12f, ARMOR = 6f;
    public static final double SPEED = 0.34;
    /** [gap-fill] Spare Puppet bodies waiting: three bodies in all. */
    public static final int SPARES = 2;
    /** [gap-fill] Half of what is shot at him he sidesteps. */
    public static final float DODGE = 0.5f;
    /** [gap-fill] Ticks between cages (20 s), Shuku (6 s) and transfers (5 s). */
    public static final int CAGE_EVERY = 400, SHUKU_EVERY = 120, TRANSFER_EVERY = 100;
    /** [gap-fill] How far he casts a cage, and how far a foe must be before he transfers beside them. */
    public static final double CAGE_RANGE = 16, TRANSFER_MIN = 6;

    /** Where a Death Perception blow on him lands. */
    public enum Strike { LEFT_SHOULDER, LEFT_ARM, ELSEWHERE }

    private int spares = SPARES;
    private @Nullable BlockPos home;
    // never raised, never cast: far enough back that every timer is ready
    private long rokudouAt = -1_000_000, cageAt = -1_000_000, shukuAt = -1_000_000, transferAt = -1_000_000;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.run");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.attack");

    public SourenAraya(EntityType<? extends SourenAraya> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, SPEED).add(Attributes.ARMOR, ARMOR).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    public int spares() { return spares; }

    public void setSpares(int n) { spares = n; }

    /** Where a spare body wakes: his place on the top floor. */
    public void setHome(BlockPos pos) { home = pos.immutable(); }

    /** Whether one of his crafts is still standing: the layers of Rokudou Kyoukai left at {@code now}. */
    public int rokudouLayers(long now) { return RokudouKyoukai.layers(rokudouAt, now); }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel sl && isAlive()) spatialTick(sl, sl.getGameTime(), getTarget());
    }

    /** One tick of his magecraft against {@code t}, his target. Public for tests (a peaceful test server lets no mob target a player). */
    public void spatialTick(ServerLevel level, long now, @Nullable LivingEntity t) {
        if (t != null && t.isAlive()) {
            double d = distanceTo(t), outer = RokudouKyoukai.RADII[RokudouKyoukai.RADII.length - 1];
            boolean ready = now >= rokudouAt + (long) RokudouKyoukai.RADII.length * RokudouKyoukai.LAYER_TICKS + RokudouKyoukai.RECAST_TICKS;
            if (ready && d <= outer + 1) {   // Fugu, Kongou, Dakatsu, Taiten, Chougyou, Ouken
                rokudouAt = now;
                MagicFx.shockwave(level, position().add(0, 0.1, 0), (float) outer, RokudouKyoukai.COLOR);
                level.playSound(null, this, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1f, 0.5f);
            }
            if (t instanceof Player && now - cageAt >= CAGE_EVERY && d <= CAGE_RANGE && !Isolation.caged(t) && hasLineOfSight(t)) {
                cageAt = now;
                Isolation.cage(level, t, this);
            }
            WorkshopBlockEntity w = hounouden(level);
            if (w != null && w.contains(t.blockPosition())) {
                if (now - transferAt >= TRANSFER_EVERY && d > TRANSFER_MIN && transfer(level, t)) transferAt = now;
                else if (now - shukuAt >= SHUKU_EVERY && hasLineOfSight(t)) {
                    shukuAt = now;
                    Shuku.fold(level, t.getBoundingBox().getCenter());
                    Stillness.hold(t, Shuku.HOLD_TICKS);
                    t.hurtServer(level, damageSources().indirectMagic(this, this), Shuku.DAMAGE);
                    level.playSound(null, t.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.6f, 0.5f);
                }
            }
        }
        int n = rokudouLayers(now);
        if (n == 0) return;
        double r = RokudouKyoukai.RADII[n - 1];
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(blockPosition()).inflate(r),
                e -> e != this && e.isAlive() && !isMine(e) && e.distanceToSqr(this) <= r * r))
            Stillness.hold(e, 10);
        if (now % 5 == 0) RokudouKyoukai.rings(level, position(), n);
    }

    /** His puppets: the residents, and his other bodies. */
    private static boolean isMine(LivingEntity e) {
        return e instanceof SourenAraya || OWNER.toString().equals(Puppets.of(e).master());
    }

    /** The Hounouden of his he stands in, or null. */
    public @Nullable WorkshopBlockEntity hounouden(ServerLevel level) {
        for (WorkshopBlockEntity w : FieldRegistry.workshops(level))
            if (!w.isRemoved() && OWNER.equals(w.owner()) && w.hounouden() && w.contains(blockPosition())) return w;
        return null;
    }

    /** Instant transfer within his Bounded Field, to the side of {@code t} he stood on. False if there is no room. */
    private boolean transfer(ServerLevel level, LivingEntity t) {
        Vec3 away = position().subtract(t.position()).multiply(1, 0, 1);
        Vec3 to = t.position().add(away.lengthSqr() < 1e-4 ? new Vec3(1.5, 0, 0) : away.normalize().scale(1.5));
        if (!level.noCollision(this, getBoundingBox().move(to.subtract(position())))) return false;
        Vec3 h = new Vec3(0, getBbHeight() * 0.5, 0);
        MagicFx.motes(level, position().add(h), 16, 0.5, 0.03, SpatialTransfer.COLOR);
        teleportTo(to.x, to.y, to.z);
        MagicFx.motes(level, to.add(h), 16, 0.5, 0.03, SpatialTransfer.COLOR);
        MagicFx.shards(level, to.add(h), 8, 0.12, SpatialTransfer.COLOR);
        return true;
    }

    /** Where on {@code araya} a blow at {@code at} lands: his left shoulder, the rest of his left arm, or elsewhere. */
    public static Strike strike(LivingEntity araya, Vec3 at) {
        double yaw = Math.toRadians(araya.yBodyRot);
        Vec3 rel = at.subtract(araya.position());
        double side = rel.x * Math.cos(yaw) + rel.z * Math.sin(yaw), up = rel.y / araya.getBbHeight();
        if (side < 0.12) return Strike.ELSEWHERE;
        return up >= 0.72 && up <= 0.88 ? Strike.LEFT_SHOULDER : up >= 0.38 && up < 0.72 ? Strike.LEFT_ARM : Strike.ELSEWHERE;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof Projectile && getRandom().nextFloat() < DODGE) {   // he dodges bullets
            MagicFx.motes(level, position().add(0, 1, 0), 6, 0.3, 0.02, RokudouKyoukai.COLOR);
            setDeltaMovement(getDeltaMovement().add(getRandom().nextBoolean() ? 0.4 : -0.4, 0.1, 0));
            return false;
        }
        if (source.getDirectEntity() instanceof Player p && Damage.isMelee(source) && EyeService.open(p) == MysticEyeType.DEATH_PERCEPTION) {
            switch (strike(this, Aim.trace(p, EyeService.RANGE).location())) {
                case LEFT_SHOULDER -> {   // the Line of Death in his left shoulder
                    amount = getMaxHealth() * 10;
                    MagicFx.sparks(level, getBoundingBox().getCenter().add(0, 0.5, 0), 16, 0.3, 0.3, 0.3, 0x0A0A18);
                }
                case LEFT_ARM -> {   // the Śarīra: EyeEvents will triple the blow; it comes to a plain one
                    amount /= 3f;
                    MagicFx.glyphs(level, position().add(0, 1.2, 0), 6, 0.4, Hounouden.GLYPH);
                }
                default -> {}
            }
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl && spares > 0) wake(sl);
    }

    /** The next spare Puppet body wakes at his home. */
    private void wake(ServerLevel level) {
        SourenAraya next = ModEntities.SOUREN_ARAYA.get().create(level, EntitySpawnReason.TRIGGERED);
        if (next == null) return;
        Vec3 at = home != null ? Vec3.atBottomCenterOf(home) : position();
        next.snapTo(at.x, at.y, at.z, getYRot(), 0);
        next.spares = spares - 1;
        next.home = home;
        level.addFreshEntity(next);
        MagicFx.motes(level, at.add(0, 1, 0), 30, 0.4, 0.03, Hounouden.YIN);
        level.playSound(null, BlockPos.containing(at), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.8f, 0.5f);
        Component news = Component.translatable(next.spares == 0 ? "message.fatemagecraft.araya_last_body" : "message.fatemagecraft.araya_spare_body")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at) < 64 * 64) p.sendSystemMessage(news);
    }

    /** The texts he leaves when the last body falls: Rokudou Kyoukai, the barrier isolated from space, Shuku. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (spares > 0) return;
        for (var craft : java.util.List.of(ModMagecraft.ROKUDOU_KYOUKAI.getId(), ModMagecraft.SPATIAL_ISOLATION.getId(), ModMagecraft.SHUKU.getId()))
            spawnAtLocation(level, GrimoireItem.written(craft, NAME, false));
    }

    /** A field of {@code owner}'s cut or broken: if the owner is Araya (or one of his bodies' cages), he feels it ({@link Isolation#pain}). */
    static void pain(ServerLevel level, UUID owner) {
        // shortcut: every loaded Araya in the level feels his building; there is only ever one awake
        if (level.getEntity(owner) instanceof SourenAraya a) a.hurtServer(level, level.damageSources().magic(), Isolation.PAIN);
        else if (OWNER.equals(owner))
            for (SourenAraya a : level.getEntities(ModEntities.SOUREN_ARAYA.get(), Entity::isAlive))
                a.hurtServer(level, level.damageSources().magic(), Isolation.PAIN);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        try {
            triggerAnim("action", "attack");
        } catch (UnsupportedOperationException headless) {
            // shortcut: the game-test server's mock players cannot take GeckoLib's payload; nobody is watching there
        }
        return super.doHurtTarget(level, target);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Spares", spares);
        if (home != null) output.putLong("Home", home.asLong());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        spares = input.getIntOr("Spares", SPARES);
        long h = input.getLongOr("Home", Long.MIN_VALUE);
        home = h == Long.MIN_VALUE ? null : BlockPos.of(h);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SourenAraya>("main", 4,
                test -> test.setAndContinue(!test.isMoving() ? IDLE : getDeltaMovement().horizontalDistanceSqr() > 0.02 ? RUN : WALK)));
        controllers.add(new AnimationController<SourenAraya>("action", 0, test -> com.geckolib.animation.object.PlayState.STOP)
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }
}
