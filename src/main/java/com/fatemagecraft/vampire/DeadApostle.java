package com.fatemagecraft.vampire;

import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A Dead Apostle (死徒, Rank VI): a human become a vampire (TYPE-MOON wiki, "Dead Apostle").
 * <ul>
 *   <li><b>Curse of Restoration</b> (復元呪詛): its body "turn[s its] time backwards to a point in
 *       which [it was] unharmed". Tied to the moon ("weakest during the new moon", strongest at
 *       full), fed by blood ("if the Dead Apostle lacks a supply of blood they will also be unable
 *       to regenerate"), and stopped by a Black Key's wound (the Purified effect).</li>
 *   <li><b>Blood</b>: every bite on the living refills it.</li>
 *   <li><b>The Dead</b>: a villager it kills rises as its corpse familiar.</li>
 *   <li><b>Mystic Eyes of Enchantment</b>: a player who meets its eyes is held (Mystic Eye Killers
 *       shut them out).</li>
 * </ul>
 * It may itself have a sire, and dies with it like any child vampire. Numbers are a gap-fill.
 */
public class DeadApostle extends TheDead {
    public static final float MAX_BLOOD = 100f;
    public static final float BITE_BLOOD = 10f;
    /** Health restored each second under a full moon; a new moon gives a quarter of it. */
    public static final float RESTORATION_PER_SECOND = 4f;
    public static final double GAZE_RANGE = 8;
    public static final float LORD_HEALTH = 160f;

    /** Below this share of its health it escapes as mist into one of its Dead, at most once a minute. */
    public static final float MIST_AT = 0.3f;
    public static final double MIST_RANGE = 32;
    public static final int MIST_COOLDOWN = 1200;

    private float blood = MAX_BLOOD;
    private int mistCooldown;
    private boolean lord;

    public DeadApostle(EntityType<? extends DeadApostle> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 40);
    }

    /**
     * The master of a lair: an older, stronger Dead Apostle (still unnamed, and no Ancestor), that
     * neither wanders off nor despawns.
     */
    public void makeLord() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(LORD_HEALTH);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12);
        setHealth(LORD_HEALTH);
        lord = true;
        setPersistenceRequired();
        setCustomName(net.minecraft.network.chat.Component.translatable("entity.fatemagecraft.dead_apostle_lord"));
    }

    public boolean isLord() { return lord; }

    public float blood() { return blood; }

    public void setBlood(float blood) { this.blood = Math.clamp(blood, 0f, MAX_BLOOD); }

    /** How far the moon carries the Curse of Restoration: 1 at full moon down to 0.25 at new moon. */
    public static float moonFactor(MoonPhase phase) {
        return 0.25f + 0.75f * DimensionType.MOON_BRIGHTNESS_PER_PHASE[phase.index()];
    }

    /** One second of the Curse of Restoration. Returns the health wound back. */
    public float restore() {
        if (hasEffect(ModEffects.PURIFIED) || blood <= 0 || getHealth() >= getMaxHealth()) return 0;
        MoonPhase phase = level().environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, position());
        float amount = Math.min(Math.min(RESTORATION_PER_SECOND * moonFactor(phase), getMaxHealth() - getHealth()), blood);
        heal(amount);
        blood -= amount;
        return amount;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || !isAlive()) return;
        if (mistCooldown > 0) mistCooldown--;
        if (tickCount % 20 == 0) restore();
        if (tickCount % 10 == 0 && getTarget() instanceof Player p && distanceToSqr(p) <= GAZE_RANGE * GAZE_RANGE) enchant(p);
    }

    /** Eye contact with the Mystic Eyes of Enchantment holds the victim where they stand. */
    public boolean enchant(Player p) {
        if (!EyeService.looksAt(p, this) || EyeService.wearsKillers(p)) return false;
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 3, false, false, true));
        return true;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living && !living.is(EntityTypeTags.UNDEAD)) setBlood(blood + BITE_BLOOD);
        return hit;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive() && mistCooldown == 0 && getHealth() < getMaxHealth() * MIST_AT) mist(level);
        return hurt;
    }

    /**
     * "Turning into mist" (TYPE-MOON wiki, "Dead Apostle"): it moves into a body double made from
     * one of its Dead, which goes to dust, and so is gone from where it was hurt. Using it to
     * escape a fight is a gap-fill. Returns false with none of its Dead in reach.
     */
    public boolean mist(ServerLevel level) {
        var doubles = level.getEntitiesOfClass(TheDead.class, getBoundingBox().inflate(MIST_RANGE),
                d -> !(d instanceof Ghoul) && getUUID().equals(d.sire()) && d.isAlive());
        if (doubles.isEmpty()) return false;
        TheDead body = java.util.Collections.min(doubles, java.util.Comparator.comparingDouble(this::distanceToSqr));
        com.fatemagecraft.vfx.MagicFx.motes(level, position().add(0, 1, 0), 40, 0.6, 0.04, BodyDouble.MIST);
        com.fatemagecraft.vfx.MagicFx.motes(level, body.position().add(0, 1, 0), 30, 0.4, 0.02, BodyDouble.DUST);
        snapTo(body.getX(), body.getY(), body.getZ(), body.getYRot(), 0);
        getNavigation().stop();
        body.discard();
        mistCooldown = MIST_COOLDOWN;
        return true;
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        if (entity instanceof Villager && raisesDead()) raiseDead(level, entity);
        return super.killedEntity(level, entity, source);
    }

    /** Whether what it kills rises as its Dead. */
    protected boolean raisesDead() { return true; }

    /** The victim's body and soul die and it rises as the Dead, bound to this vampire. */
    public @Nullable TheDead raiseDead(ServerLevel level, LivingEntity victim) {
        TheDead dead = ModEntities.THE_DEAD.get().create(level, EntitySpawnReason.CONVERSION);
        if (dead == null) return null;
        dead.snapTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0);
        dead.setSire(getUUID());
        level.addFreshEntity(dead);
        return dead;
    }

    // It keeps its mind: no groaning.
    @Override protected @Nullable SoundEvent getAmbientSound() { return null; }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("Blood", blood);
        output.putBoolean("Lord", lord);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        blood = input.getFloatOr("Blood", MAX_BLOOD);
        lord = input.getBooleanOr("Lord", false);
    }
}
