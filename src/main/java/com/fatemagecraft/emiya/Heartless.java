package com.fatemagecraft.emiya;

import com.fatemagecraft.magecraft.craft.GandrEntity;
import com.fatemagecraft.network.VfxPayload;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Doctor Heartless, the former Dean of Modern Magecraft Theory, only as far as Norikata's remains
 * need him. TYPE-MOON wiki ("Doctor Heartless"): tall and sleek, fiery red hair, pale white skin, "a
 * suit as blue as the sea", a congenial smile; his element Earth, "most skilled at excavation", he
 * smuggled materials out of the Spiritual Tomb of Albion; the Fairies gave him "Mystic Eyes that
 * could temporarily steal the sight of another"; "half dead and chugging mana potions to keep himself
 * alive"; he stole Norikata Emiya's Sealing-Designated remains to use the Emiya magecraft.
 *
 * <ul>
 *   <li>Found, at most once a world, digging in one of Albion's bubbles ({@link #CHANCE}). When the
 *       bubble closes he withdraws through it, as he did through the rift.</li>
 *   <li>His eyes steal a foe's sight ({@value #STEAL_TICKS} ticks of Blindness, every 12 s).</li>
 *   <li>With Norikata's jar he Double-Accels when a foe closes in (every 20 s), and the World
 *       corrects him for it; below half health he drinks a mana potion (every 30 s).</li>
 *   <li>Slain, he leaves the jar.</li>
 * </ul>
 * Gap-fills: where he is found, how often, all numbers, the Gandr he fires (canon names no attack
 * craft), the potion's healing. Left out: Faker and the Shadow Ascension (a Servant, with the Holy
 * Grail War), his life as Kurou Adashino and his apprentices.
 */
public class Heartless extends Monster implements RangedAttackMob, com.geckolib.animatable.GeoEntity {
    public static final float CHANCE = 1 / 12f;
    public static final int STEAL_TICKS = 60;
    private static final int FAIRY = 0xBFE8D8;
    private int eyesReady, accelReady, potionReady;

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    public Heartless(EntityType<? extends Heartless> type, Level level) {
        super(type, level);
        setCustomName(Component.translatable("entity.fatemagecraft.heartless"));
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    /** A bubble just opened: he may be there, digging. */
    public static void maybeIn(ServerLevel level, BlockPos floor) {
        if (slain(level) || level.getRandom().nextFloat() >= CHANCE) return;
        Heartless h = ModEntities.HEARTLESS.get().create(level, EntitySpawnReason.EVENT);
        if (h == null) return;
        h.snapTo(floor.getX() + 2.5, floor.getY(), floor.getZ() + 0.5, 0, 0);
        level.addFreshEntity(h);
    }

    public static boolean slain(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.HEARTLESS_SLAIN);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 30, 16f));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        eyesReady--; accelReady--; potionReady--;
        LivingEntity t = getTarget();
        if (t != null && t.isAlive() && hasLineOfSight(t)) {
            if (eyesReady <= 0 && distanceTo(t) < 20) stealSight(t);
            if (accelReady <= 0 && distanceTo(t) < 8 && !TimeAlter.altered(this)) {
                TimeAlter.alter(this, 2, 1f);   // through Norikata's circuits
                accelReady = 400;
            }
        }
        if (potionReady <= 0 && getHealth() < getMaxHealth() / 2) {
            heal(20);
            playSound(SoundEvents.GENERIC_DRINK.value(), 1f, 1f);
            MagicFx.motes(level, position().add(0, 1.2, 0), 10, 0.3, 0.03, 0x9CE8FF);
            potionReady = 600;
        }
    }

    /** The Fairies' gift: the foe's sight, taken for a while. Public for tests. */
    public void stealSight(LivingEntity t) {
        t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, STEAL_TICKS, 0, false, false, true), this);
        MagicFx.eye(VfxPayload.Kind.MARK, this, FAIRY, 0.8f, 30);
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f, 1.4f);
        eyesReady = 240;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        GandrEntity bolt = new GandrEntity(level(), this, 1.5f);
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        bolt.shoot(dx, target.getY(0.6) - bolt.getY(), dz, 1.8f, 2f);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.EVOKER_CAST_SPELL, 0.7f, 1.0f);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        spawnAtLocation(level, new ItemStack(ModItems.NORIKATA_REMAINS.get()));
        level.getServer().overworld().setData(ModAttachments.HEARTLESS_SLAIN, true);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<Heartless>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
