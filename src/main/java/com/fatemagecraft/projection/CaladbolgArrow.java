package com.fatemagecraft.projection;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Caladbolg II in flight: a spiralling bolt that pierces every creature in its path and, where it
 * strikes stone or runs out its flight, detonates as a Broken Phantasm (TYPE-MOON wiki: an A-rank
 * Broken Phantasm whose detonation razed a cemetery; the blast here hurts creatures and breaks no
 * blocks).
 */
public class CaladbolgArrow extends ThrowableItemProjectile {
    public static final float PIERCE_DAMAGE = 18f;
    public static final float BURST_POWER = 5f;
    private static final int MAX_TICKS = 60;
    private final Set<Integer> pierced = new HashSet<>();

    public CaladbolgArrow(EntityType<? extends CaladbolgArrow> type, Level level) {
        super(type, level);
    }

    public CaladbolgArrow(Level level, LivingEntity owner, ItemStack ammo) {
        super(ProjectionRegistry.CALADBOLG_ARROW.get(), owner, level, ammo.copyWithCount(1));
    }

    @Override protected Item getDefaultItem() { return ProjectionRegistry.CALADBOLG.get(); }

    @Override protected double getDefaultGravity() { return 0; }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl) || isRemoved()) return;
        // The spiral that twists space round it: two strands of light winding about its path.
        Vec3 d = getDeltaMovement().normalize();
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(d);
        for (int strand = 0; strand < 2; strand++) {
            double a = tickCount * 0.9 + strand * Math.PI;
            Vec3 p = position().add(side.scale(Math.cos(a) * 0.45)).add(up.scale(Math.sin(a) * 0.45));
            MagicFx.motes(sl, p, 1, 0.01, 0.0, 0xBFD8FF);
        }
        if (tickCount > MAX_TICKS) detonate(sl);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != getOwner() && !pierced.contains(target.getId()) && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        pierced.add(target.getId());
        target.hurtServer(sl, damageSources().thrown(this, getOwner()), PIERCE_DAMAGE);
    }

    @Override
    protected void onHit(HitResult hit) {
        if (hit.getType() == HitResult.Type.ENTITY) { onHitEntity((EntityHitResult) hit); return; }   // pierce and fly on
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) detonate(sl);
    }

    private void detonate(ServerLevel sl) {
        PhantasmEntity.burst(sl, position(), BURST_POWER, getOwner() instanceof LivingEntity o ? o : null);
        discard();
    }
}
