package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A Gandr curse bolt: flies straight (no gravity), trails black-red smoke, and is gone after
 * {@value #LIFETIME} ticks. Its Mystery is not saved; a bolt reloaded from disk simply fades.
 */
public class GandrEntity extends ThrowableItemProjectile {
    public static final int LIFETIME = 40;
    public static final int CURSE_COLOR = 0x8B0A1A;
    public static final int SHADOW_COLOR = 0x1A0508;

    private float mystery = 1f;

    public GandrEntity(EntityType<? extends GandrEntity> type, Level level) {
        super(type, level);
    }

    public GandrEntity(Level level, LivingEntity owner, float mystery) {
        super(ModEntities.GANDR.get(), owner, level, new ItemStack(ModItems.GANDR_ORB.get()));
        this.mystery = mystery;
    }

    public float mystery() { return mystery; }

    public static float damage(float mystery) { return 2f + 1.5f * mystery; }

    @Override protected Item getDefaultItem() { return ModItems.GANDR_ORB.get(); }
    @Override protected double getDefaultGravity() { return 0.0; }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(CURSE_COLOR, 0.9f), getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0);
            sl.sendParticles(new DustParticleOptions(SHADOW_COLOR, 1.1f), getX(), getY(), getZ(), 1, 0.08, 0.08, 0.08, 0);
            if (tickCount > LIFETIME) discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(level() instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        // A curse, not a blow: every bolt of a machine-gun burst lands.
        target.damageCooldownTime = 0;
        target.hurtServer(sl, damageSources().indirectMagic(this, getOwner()), damage(mystery));
        int duration = (int) (100 + 60 * mystery);
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, mystery >= 2.5f ? 1 : 0));
        if (mystery >= 2f) target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(CURSE_COLOR, 1.2f), getX(), getY(), getZ(), 14, 0.2, 0.2, 0.2, 0);
            sl.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.02);
            discard();
        }
    }
}
