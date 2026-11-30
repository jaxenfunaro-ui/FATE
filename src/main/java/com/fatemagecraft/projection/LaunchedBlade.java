package com.fatemagecraft.projection;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A sword from Unlimited Blade Works: it rises behind its owner, hangs for a moment, then flies
 * point first at what they were looking at and is gone where it strikes. It strikes as hard as the
 * blade would in the hand.
 */
public class LaunchedBlade extends ThrowableItemProjectile {
    private static final double SPEED = 2.6;
    private Vec3 target = Vec3.ZERO;
    private int hover;

    public LaunchedBlade(EntityType<? extends LaunchedBlade> type, Level level) {
        super(type, level);
    }

    public LaunchedBlade(Level level, LivingEntity owner, ItemStack blade, Vec3 at, Vec3 target, int hover) {
        super(ProjectionRegistry.LAUNCHED_BLADE.get(), owner, level, blade.copyWithCount(1));
        setPos(at.x, at.y, at.z);
        this.target = target;
        this.hover = hover;
        setDeltaMovement(target.subtract(at).normalize().scale(0.01));   // already pointing at its mark
    }

    @Override protected Item getDefaultItem() { return Items.IRON_SWORD; }
    @Override protected double getDefaultGravity() { return 0; }

    @Override
    public void tick() {
        if (tickCount < hover) {
            setDeltaMovement(target.subtract(position()).normalize().scale(0.01));
        } else if (tickCount == hover) {
            setDeltaMovement(target.subtract(position()).normalize().scale(SPEED));
        }
        super.tick();
        if (level() instanceof ServerLevel sl && tickCount > hover + 60) {
            MagicFx.motes(sl, position(), 6, 0.2, 0.02, 0xFFB060);
            discard();
        }
    }

    /** What the blade deals: its attack damage in the hand (fists deal 1). */
    public static float damage(ItemStack blade) {
        return (float) blade.getAttributeModifiers().compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return e != getOwner() && !(e instanceof LaunchedBlade) && super.canHitEntity(e);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level() instanceof ServerLevel sl && hit.getEntity() instanceof LivingEntity target)
            target.hurtServer(sl, damageSources().thrown(this, getOwner()), damage(getItem()));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            MagicFx.shards(sl, position(), 8, 0.15, 0xE8EEF4);
            discard();
        }
    }
}
