package com.fatemagecraft.projection;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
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
 * A thrown Kanshou or Bakuya. Thrown while its partner is held, the married blades "attract each
 * other" (TYPE-MOON wiki): it flies out, turns, and comes back to the hand it left, cutting
 * whatever it passes on the way out and back. Thrown alone it simply flies and drops.
 */
public class MarriedBladeEntity extends ThrowableItemProjectile {
    public static final float DAMAGE = 7f;
    private static final int OUT_TICKS = 12;
    private boolean returns;
    private InteractionHand hand = InteractionHand.MAIN_HAND;
    private boolean comingBack;
    private final Set<Integer> struck = new HashSet<>();

    public MarriedBladeEntity(EntityType<? extends MarriedBladeEntity> type, Level level) {
        super(type, level);
    }

    public MarriedBladeEntity(Level level, LivingEntity owner, ItemStack blade, InteractionHand hand, boolean returns) {
        super(ProjectionRegistry.MARRIED_BLADE.get(), owner, level, blade.copy());
        this.hand = hand;
        this.returns = returns;
    }

    @Override protected Item getDefaultItem() { return ProjectionRegistry.KANSHOU.get(); }

    @Override protected double getDefaultGravity() { return returns ? 0 : 0.02; }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl) || !returns || isRemoved()) return;
        if (!(getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != level()) {
            dropBlade(sl);
            return;
        }
        if (tickCount >= OUT_TICKS && !comingBack) { comingBack = true; struck.clear(); }
        if (comingBack) {
            Vec3 to = owner.getEyePosition().subtract(0, 0.4, 0).subtract(position());
            if (to.length() < Math.max(1.2, getDeltaMovement().length())) { catchBack(sl, owner); return; }   // within this tick's reach: never overshoot and circle
            setDeltaMovement(getDeltaMovement().scale(0.6).add(to.normalize().scale(1.1)));
            noPhysics = true;
            if (tickCount > 120) catchBack(sl, owner);   // never lost for long
        }
        if (tickCount % 2 == 0) MagicFx.sparks(sl, position(), 1, 0.05, 0.05, 0.05, getItem().is(ProjectionRegistry.KANSHOU.get()) ? 0x8A8AA0 : 0xF4F4FF);
    }

    private void catchBack(ServerLevel sl, ServerPlayer owner) {
        ItemStack blade = getItem().copy();
        if (owner.getItemInHand(hand).isEmpty()) owner.setItemInHand(hand, blade);
        else if (!owner.getInventory().add(blade)) owner.spawnAtLocation(sl, blade);
        sl.playSound(null, owner, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 0.8f);
        discard();
    }

    private void dropBlade(ServerLevel sl) {
        spawnAtLocation(sl, getItem().copy());
        discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != getOwner() && !struck.contains(target.getId()) && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel sl) || !(hit.getEntity() instanceof LivingEntity target)) return;
        struck.add(target.getId());
        float dmg = DAMAGE + (ArsenalItems.isOveredge(getItem(), sl.getGameTime()) ? 4f : 0f);
        target.hurtServer(sl, damageSources().thrown(this, getOwner()), dmg);
    }

    @Override
    protected void onHit(HitResult hit) {
        if (hit.getType() == HitResult.Type.ENTITY) { onHitEntity((EntityHitResult) hit); return; }   // cut through and keep flying
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            if (returns && getOwner() instanceof ServerPlayer owner) comingBack = true;   // glance off the wall and turn home
            else dropBlade(sl);
        }
    }
}
