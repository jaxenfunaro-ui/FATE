package com.fatemagecraft.church;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A standing Temple (TYPE-MOON wiki, "Sacraments": Other Sacraments): a Bounded Field "strong
 * enough to completely contain fourteen Rank III Undead. Merely touching the barriers of purple
 * light causes the vampires' bodies to melt as if they were exposed to sunlight." Vampires inside
 * cannot leave and those outside cannot enter; whichever touches the wall burns and is thrown back.
 */
public class TempleEntity extends Entity {
    public static final float RADIUS = 6f;
    public static final int LIFE_TICKS = 600;
    public static final float BURN = 6f;
    private static final int PURPLE = 0x9A5CFF;

    public TempleEntity(EntityType<? extends TempleEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        if (tickCount > LIFE_TICKS) { discard(); return; }
        if (tickCount % 20 == 1) MagicFx.shockwave(sl, position().add(0, 0.1, 0), RADIUS, PURPLE);
        if (tickCount % 5 == 0) wall(sl);
    }

    /** Burns and throws back every vampire touching the wall. */
    public void wall(ServerLevel sl) {
        Vec3 c = position();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RADIUS + 2), e -> e.isAlive() && com.fatemagecraft.vampire.Vampirism.isVampiric(e))) {
            Vec3 d = new Vec3(e.getX() - c.x, 0, e.getZ() - c.z);
            double dist = d.length();
            if (Math.abs(dist - RADIUS) > 1) continue;
            e.igniteForSeconds(3);
            e.hurtServer(sl, sl.damageSources().magic(), BURN);
            Vec3 back = (dist < 1e-3 ? new Vec3(1, 0, 0) : d.normalize()).scale(dist < RADIUS ? -0.8 : 0.8);
            e.setDeltaMovement(back.x, 0.2, back.z);
            e.needsSync = true;
            e.syncVelocity = true;   // needsSync reaches only other clients; a player moves itself
            MagicFx.sparks(sl, e.position().add(0, e.getBbHeight() * 0.5, 0), 10, 0.3, 0.5, 0.3, PURPLE);
        }
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
    @Override protected void readAdditionalSaveData(ValueInput input) {}
}
