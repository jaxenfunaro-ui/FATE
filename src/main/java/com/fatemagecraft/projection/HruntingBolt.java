package com.fatemagecraft.projection;

import com.fatemagecraft.util.Aim;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hrunting in flight: "a red-glowing magical bullet" that "keeps chasing the target, even after
 * being parried or dodged, as long as Archer keeps aiming" (TYPE-MOON wiki). Each tick it turns
 * toward the creature its archer is looking at; with nothing in their sights it flies straight.
 */
public class HruntingBolt extends ThrowableItemProjectile {
    public static final float DAMAGE = 16f;
    public static final double AIM_RANGE = 96;
    private static final double SPEED = 2.4, TURN = 0.35;
    private static final int MAX_TICKS = 200;
    private static final int RED = 0xE0242E;

    public HruntingBolt(EntityType<? extends HruntingBolt> type, Level level) {
        super(type, level);
    }

    public HruntingBolt(Level level, LivingEntity owner, ItemStack ammo) {
        super(ProjectionRegistry.HRUNTING_BOLT.get(), owner, level, ammo.copyWithCount(1));
    }

    @Override protected Item getDefaultItem() { return ProjectionRegistry.HRUNTING.get(); }

    @Override protected double getDefaultGravity() { return 0; }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl) || isRemoved()) return;
        if (tickCount > MAX_TICKS) { discard(); return; }
        if (getOwner() instanceof Player archer && archer.isAlive()
                && Aim.trace(archer, AIM_RANGE).entity() instanceof LivingEntity quarry) {
            Vec3 want = quarry.position().add(0, quarry.getBbHeight() / 2, 0).subtract(position()).normalize().scale(SPEED);
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.add(want.subtract(v).scale(TURN)).normalize().scale(SPEED));
        }
        MagicFx.motes(sl, position(), 3, 0.06, 0.01, RED);
        MagicFx.sparks(sl, position(), 1, 0.05, 0.05, 0.05, RED);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != getOwner() && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        target.hurtServer(sl, damageSources().thrown(this, getOwner()), DAMAGE);
        MagicFx.shockwave(sl, position(), 2.5f, RED);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            MagicFx.shards(sl, position(), 10, 0.2, RED);
            discard();
        }
    }
}
