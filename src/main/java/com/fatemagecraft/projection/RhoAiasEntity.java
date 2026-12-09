package com.fatemagecraft.projection;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rho Aias held up: a flower of light petals in a plane in front of its caster, turning with
 * their gaze. It stops projectiles only (arrows, thrown and fired weapons, Broken Phantasms):
 * creatures and blows pass. Each petal soaks {@value #PETAL_STRENGTH} damage before it breaks, and
 * what is left of a blow carries into the next. It drains prana each second and falls when the
 * prana runs out, every petal is gone, the caster closes the hand that holds it, or after
 * {@value #MAX_TICKS} ticks.
 * <p>A Servant's (EMIYA's, Holy Grail War step 16, {@code grail.Servants#guard}) is anchored where he raised it
 * before his Master, facing the volley, costs nothing more while it stands and falls after
 * {@value #ANCHORED_TICKS} ticks [gap-fill]; it also catches what would strike the Master it wards.
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public class RhoAiasEntity extends Entity {
    public static final float PETAL_STRENGTH = 40f;     // gap-fill: "a fortress wall"
    public static final float UPKEEP = 6f;              // prana each second while held up
    public static final double RADIUS = 2.4, DISTANCE = 1.6;
    public static final int MAX_TICKS = 1200, ANCHORED_TICKS = 100;
    private static final int PINK = 0xF0347E;

    private static final EntityDataAccessor<Integer> PETALS = SynchedEntityData.defineId(RhoAiasEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MAX = SynchedEntityData.defineId(RhoAiasEntity.class, EntityDataSerializers.INT);
    private static final Map<UUID, RhoAiasEntity> HELD = new ConcurrentHashMap<>();

    private UUID owner;
    /** Whom an anchored shield guards (its caster's Master), or null. */
    private UUID ward;
    private boolean anchored;
    private float soaked;   // damage the outermost petal has taken

    public RhoAiasEntity(EntityType<? extends RhoAiasEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Raises (or renews) the caster's shield with {@code petals} petals. */
    public static RhoAiasEntity raise(LivingEntity caster, int petals) {
        return raise(caster, petals, null, null, null);
    }

    /**
     * Raises it anchored at {@code at} facing {@code facing}, guarding {@code ward} (a Servant's before its Master);
     * with {@code at} null it is held before the caster and turns with their gaze.
     */
    public static RhoAiasEntity raise(LivingEntity caster, int petals, Vec3 at, Vec3 facing, LivingEntity ward) {
        RhoAiasEntity old = HELD.get(caster.getUUID());
        if (old != null && !old.isRemoved()) old.discard();
        RhoAiasEntity e = new RhoAiasEntity(ProjectionRegistry.RHO_AIAS.get(), caster.level());
        e.owner = caster.getUUID();
        e.entityData.set(PETALS, petals);
        e.entityData.set(MAX, petals);
        if (at != null) {
            e.anchored = true;
            e.ward = ward == null ? null : ward.getUUID();
            Vec3 n = facing.normalize();
            e.snapTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-n.x, n.z)), (float) Math.toDegrees(Math.asin(-n.y)));
        } else e.follow(caster);
        caster.level().addFreshEntity(e);
        HELD.put(caster.getUUID(), e);
        ServerLevel sl = (ServerLevel) caster.level();
        sl.playSound(null, caster, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.6f);
        MagicFx.shockwave(sl, e.position(), (float) RADIUS, PINK);
        return e;
    }

    public static RhoAiasEntity heldBy(LivingEntity p) {
        RhoAiasEntity e = HELD.get(p.getUUID());
        return e != null && !e.isRemoved() ? e : null;
    }

    public int petals() { return entityData.get(PETALS); }
    public int maxPetals() { return entityData.get(MAX); }
    /** The way the shield faces: out from its caster. */
    public Vec3 facing() { return Vec3.directionFromRotation(getXRot(), getYRot()); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PETALS, 0);
        builder.define(MAX, 0);
    }

    private void follow(LivingEntity caster) {
        Vec3 at = caster.getEyePosition().add(caster.getViewVector(1f).scale(DISTANCE)).subtract(0, 0.2, 0);
        snapTo(at.x, at.y, at.z, caster.getYRot(), caster.getXRot());
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        LivingEntity caster = owner != null && sl.getEntity(owner) instanceof LivingEntity le ? le : null;
        if (caster == null || !caster.isAlive() || caster.level() != sl || tickCount > (anchored ? ANCHORED_TICKS : MAX_TICKS)
                || !anchored && !caster.getMainHandItem().isEmpty()) {
            fall(sl);
            return;
        }
        if (!anchored) follow(caster);
        if (tickCount % 20 == 0 && caster instanceof ServerPlayer sp && !anchored && !sp.isCreative()
                && !PranaService.channel(sp, ModAttachments.get(sp), UPKEEP, Element.SWORD).success()) {
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.rho_aias_spent").withStyle(ChatFormatting.GRAY));
            fall(sl);
            return;
        }
        Vec3 n = facing();
        for (Projectile p : sl.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(RADIUS + 4))) {
            if (p.isRemoved() || p.getOwner() == caster) continue;
            Vec3 v = p.getDeltaMovement();
            if (v.dot(n) >= 0) continue;                          // only what comes at the caster
            Vec3 c = position();
            double s0 = p.position().subtract(c).dot(n), s1 = p.position().add(v).subtract(c).dot(n);
            if (s0 < -0.4 || s1 > 0.4) continue;                  // not crossing the plane this tick
            double t = Math.abs(s0 - s1) < 1e-6 ? 0 : Math.max(0, Math.min(1, s0 / (s0 - s1)));
            Vec3 cross = p.position().add(v.scale(t));
            Vec3 off = cross.subtract(c);
            if (off.subtract(n.scale(off.dot(n))).length() > RADIUS) continue;
            absorb(sl, caster, p, cross);
            if (isRemoved()) return;
        }
    }

    /** Stops {@code p} at the shield; its force wears through the petals. */
    public void absorb(ServerLevel sl, LivingEntity caster, Projectile p, Vec3 at) {
        float force = force(p);
        p.discard();
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.4f);
        MagicFx.sparks(sl, at, 14, 0.15, 0.15, 0.15, PINK);
        soaked += force;
        while (soaked >= PETAL_STRENGTH && petals() > 0) {
            soaked -= PETAL_STRENGTH;
            breakPetal(sl, caster);
        }
        if (petals() <= 0) fall(sl);
    }

    private void breakPetal(ServerLevel sl, LivingEntity caster) {
        entityData.set(PETALS, petals() - 1);
        MagicFx.shards(sl, position(), 24, 0.35, PINK);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2f, 0.7f);
        caster.hurtServer(sl, sl.damageSources().magic(), 2f);   // the arm that holds it
        if (caster instanceof ServerPlayer sp)
            sp.sendOverlayMessage(Component.translatable("message.fatemagecraft.rho_aias_petal", petals()).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private void fall(ServerLevel sl) {
        MagicFx.motes(sl, position(), 30, RADIUS / 2, 0.04, PINK);
        if (owner != null) HELD.remove(owner, this);
        discard();
    }

    /** How hard a projectile strikes the shield. */
    public static float force(Projectile p) {
        if (p instanceof CaladbolgArrow) return CaladbolgArrow.PIERCE_DAMAGE + CaladbolgArrow.BURST_POWER * 6;
        if (p instanceof HruntingBolt) return HruntingBolt.DAMAGE;
        if (p instanceof PhantasmEntity ph) return PhantasmEntity.power(ph.getItem()) * 8;
        if (p instanceof AbstractArrow a) return (float) (2.0 * a.getDeltaMovement().length());   // vanilla: base damage 2 x speed
        return 6f;
    }

    /** Anything that would still strike the caster from in front is caught by the shield. */
    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent event) {
        Projectile p = event.getProjectile();
        if (!(p.level() instanceof ServerLevel sl) || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity struck)) return;
        RhoAiasEntity shield = heldBy(struck);
        if (shield == null) shield = sl.getEntitiesOfClass(RhoAiasEntity.class, struck.getBoundingBox().inflate(RADIUS + DISTANCE + 1),
                s -> !s.isRemoved() && struck.getUUID().equals(s.ward)).stream().findFirst().orElse(null);
        if (shield == null || p.getOwner() == struck || p.getDeltaMovement().dot(shield.facing()) >= 0) return;
        LivingEntity caster = shield.owner != null && sl.getEntity(shield.owner) instanceof LivingEntity le ? le : null;
        if (caster == null) return;
        event.setCanceled(true);
        shield.absorb(sl, caster, p, shield.position());
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override public boolean shouldBeSaved() { return false; }

    @Override protected void addAdditionalSaveData(ValueOutput output) {}
    @Override protected void readAdditionalSaveData(ValueInput input) {}
}
