package com.fatemagecraft.projection;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A blade stuck in the ground "like a grave marker", as in Unlimited Blade Works' wasteland, for
 * the hill of swords (Phase 9; the site is a gap-fill the user chose). Seeing it records it
 * ({@link StructuralGrasp}); one that can be pulled comes free into the hand of whoever takes it,
 * and the rest stay planted.
 */
public class EmbeddedBlade extends Entity {
    private static final EntityDataAccessor<ItemStack> BLADE = SynchedEntityData.defineId(EmbeddedBlade.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> TILT = SynchedEntityData.defineId(EmbeddedBlade.class, EntityDataSerializers.FLOAT);
    private boolean pullable;

    public EmbeddedBlade(EntityType<? extends EmbeddedBlade> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static EmbeddedBlade plant(Level level, Vec3 at, ItemStack blade, float yaw, float tilt, boolean pullable) {
        EmbeddedBlade e = new EmbeddedBlade(ProjectionRegistry.EMBEDDED_BLADE.get(), level);
        e.setBlade(blade);
        e.entityData.set(TILT, tilt);
        e.pullable = pullable;
        e.snapTo(at.x, at.y, at.z, yaw, 0);
        return e;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLADE, ItemStack.EMPTY);
        builder.define(TILT, 0f);
    }

    public ItemStack blade() { return entityData.get(BLADE); }
    public void setBlade(ItemStack s) { entityData.set(BLADE, s.copyWithCount(1)); }
    public float tilt() { return entityData.get(TILT); }
    public boolean pullable() { return pullable; }

    @Override public boolean isPickable() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (!(level() instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!pullable) {
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.fatemagecraft.blade_held_fast"));
            return InteractionResult.CONSUME;
        }
        ItemStack out = blade().copy();
        if (!player.getInventory().add(out)) player.spawnAtLocation(sl, out);
        MagicFx.motes(sl, position().add(0, 0.4, 0), 8, 0.15, 0.03, 0xB8C4CC);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1f, 0.6f);
        discard();
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("blade", ItemStack.CODEC, blade().isEmpty() ? new ItemStack(net.minecraft.world.item.Items.IRON_SWORD) : blade());
        output.putFloat("tilt", tilt());
        output.putBoolean("pullable", pullable);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        input.read("blade", ItemStack.CODEC).ifPresent(this::setBlade);
        entityData.set(TILT, input.getFloatOr("tilt", 0f));
        pullable = input.getBooleanOr("pullable", false);
    }
}
