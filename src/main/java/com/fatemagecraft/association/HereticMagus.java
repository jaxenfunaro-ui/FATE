package com.fatemagecraft.association;

import com.fatemagecraft.item.MagicCrestItem;
import com.fatemagecraft.magecraft.craft.GandrEntity;
import com.fatemagecraft.magus.MagicCrest;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A heretic magus, one "who [has] deviated from the norms of the Association" (TYPE-MOON wiki,
 * "Mage's Association": Enforcer), the everyday prey of Enforcers and freelancers. Freelancers like
 * Kiritsugu made "a living stealing the prey of the Enforcers and selling the Magic Crests back to
 * the Association": slain, a heretic leaves their crest, which a clerk buys as a bounty.
 * Gap-fills: it roams the night, fires Gandr, and its crest's tier ({@link #MAX_CREST_TIER} at most).
 */
public class HereticMagus extends Monster implements RangedAttackMob, com.geckolib.animatable.GeoEntity {
    /** The lineage written on a heretic's crest, by which clerks know a bounty. */
    public static final String LINEAGE = "Heretic";
    public static final int MAX_CREST_TIER = 3;
    /** Chance a slain heretic carries an Atlas text (Thought Acceleration or Memory Partition). */
    public static final float ATLAS_TEXT_CHANCE = 0.1f;

    /** A grimoire of Atlas thought magecraft. Canon: what Atlas makes "must never leave"; this one did. */
    public static net.minecraft.world.item.ItemStack atlasText(boolean partition) {
        var craft = partition ? com.fatemagecraft.registry.ModMagecraft.MEMORY_PARTITION : com.fatemagecraft.registry.ModMagecraft.THOUGHT_ACCELERATION;
        return com.fatemagecraft.lineage.GrimoireItem.written(craft.getId(), "Atlas", true);
    }

    private final com.geckolib.animatable.instance.AnimatableInstanceCache geoCache = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private static final com.geckolib.animation.RawAnimation IDLE = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.idle");
    private static final com.geckolib.animation.RawAnimation WALK = com.geckolib.animation.RawAnimation.begin().thenLoop("animation.walk");

    public HereticMagus(EntityType<? extends HereticMagus> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 40, 14f));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Enforcer.class, true));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        GandrEntity bolt = new GandrEntity(level(), this, 1f);
        ModernTheory.witness(this, com.fatemagecraft.registry.ModMagecraft.GANDR.getId());
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double dy = target.getY(0.6) - bolt.getY();
        bolt.shoot(dx, dy, dz, 1.6f, 4f);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.EVOKER_CAST_SPELL, 0.7f, 1.2f);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        // Sisigou's materials: a necromancer takes what he needs from a dead magus [gap-fill: these drops]
        spawnAtLocation(level, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.MAGUS_FINGER.get(), 1 + getRandom().nextInt(3)));
        spawnAtLocation(level, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.MAGUS_HEART.get()));
        spawnAtLocation(level, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.TEETH_AND_NAILS.get()));
        // a renegade alchemist of Atlas among them carries the Institute's thought magecraft [gap-fill]
        if (getRandom().nextFloat() < ATLAS_TEXT_CHANCE) spawnAtLocation(level, atlasText(getRandom().nextBoolean()));
        // [gap-fill] one who strayed from the Ainsworth, the old lineage outside the Clock Tower, carries their Displacement
        if (getRandom().nextFloat() < com.fatemagecraft.field.Displacement.GRIMOIRE_CHANCE) spawnAtLocation(level, com.fatemagecraft.field.Displacement.grimoire());
        spawnAtLocation(level, MagicCrestItem.of(new MagicCrest(1 + getRandom().nextInt(MAX_CREST_TIER), LINEAGE, List.of(), 0)));
    }

    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<HereticMagus>("main", 4,
                test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
    }

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
