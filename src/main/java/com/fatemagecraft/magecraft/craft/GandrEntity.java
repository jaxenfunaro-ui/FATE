package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModItems;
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
import net.minecraft.world.phys.Vec3;
import com.fatemagecraft.vfx.MagicFx;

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

    /** Client only: recent positions, newest first, for the renderer's trail. */
    private final java.util.ArrayDeque<Vec3> trail = new java.util.ArrayDeque<>();
    private static final int TRAIL_LENGTH = 7;

    public java.util.Collection<Vec3> trail() { return trail; }

    @Override
    public void tick() {
        if (level().isClientSide()) {
            trail.addFirst(position());
            while (trail.size() > TRAIL_LENGTH) trail.removeLast();
        }
        super.tick();
        if (level() instanceof ServerLevel sl) {
            if (tickCount % 2 == 0) MagicFx.curse(sl, position(), 1, 0.06, 0.01);
            if (tickCount > LIFETIME) discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(level() instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity aimedAt)) return;
        LivingEntity target = com.fatemagecraft.witchcraft.WitchCrafts.returned(aimedAt, getOwner());   // a curse reflected
        // A curse, not a blow: every bolt of a machine-gun burst lands.
        target.damageCooldownTime = 0;
        target.hurtServer(sl, damageSources().indirectMagic(this, getOwner()), damage(mystery));
        int duration = (int) (100 + 60 * mystery);
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, mystery >= 2.5f ? 1 : 0, false, false, true));
        if (mystery >= 2f) target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false, true));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            MagicFx.curse(sl, position(), 10, 0.15, 0.04);
            MagicFx.motes(sl, position(), 8, 0.1, 0.12, CURSE_COLOR);
            discard();
        }
    }
}
