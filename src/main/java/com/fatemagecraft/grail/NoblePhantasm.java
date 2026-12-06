package com.fatemagecraft.grail;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/**
 * Noble Phantasms, each its owner's (TYPE-MOON wiki pages of the same names). A Servant releases them at its
 * Master's order, the Master paying {@link #cost}; a magus can borrow one by Spiritual Evocation
 * ({@link SpiritualEvocation}).
 * <ul>
 *   <li><b>Excalibur, Sword of Promised Victory</b> (Artoria): Anti-Fortress, A++, range 1~99, up to 1000
 *       targets. A beam of light {@value #EXCALIBUR_RANGE} blocks long that strikes all in its path.</li>
 *   <li><b>Invisible Air, Barrier of the Wind King</b> (Artoria): C, Anti-Unit, range 1~2. A sheath of wind
 *       compressed round the blade; released, the wind strikes as a blast (Strike Air).</li>
 * </ul>
 * Gap-fills: every number; Excalibur breaking no blocks.
 */
public enum NoblePhantasm {
    EXCALIBUR(ServantKind.ARTORIA, 120f, 0xFFC428),
    INVISIBLE_AIR(ServantKind.ARTORIA, 15f, 0xD8F0FF);

    public static final double EXCALIBUR_RANGE = 64;
    public static final float EXCALIBUR_DAMAGE = 60f;
    public static final float STRIKE_AIR_DAMAGE = 10f;

    public final ServantKind owner;
    /** Magical energy the Master pays for the Servant to release it. */
    public final float cost;
    public final int color;

    NoblePhantasm(ServantKind owner, float cost, int color) {
        this.owner = owner;
        this.cost = cost;
        this.color = color;
    }

    public String key() { return "noble_phantasm.fatemagecraft." + name().toLowerCase(java.util.Locale.ROOT); }

    /** The Noble Phantasm a Servant releases at its Master's order, or null if its own is not here yet. */
    public static NoblePhantasm primary(ServantKind kind) {
        return switch (kind) {
            case ARTORIA -> EXCALIBUR;
            default -> null;
        };
    }

    /** Releases it from {@code user} along {@code dir}; {@code spare} are never struck (the user's own side). */
    public void release(LivingEntity user, Vec3 dir, Predicate<Entity> spare) {
        if (!(user.level() instanceof ServerLevel level)) return;
        Vec3 look = dir.normalize();
        switch (this) {
            case EXCALIBUR -> {
                Vec3 eye = user.getEyePosition();
                Vec3 end = eye.add(look.scale(EXCALIBUR_RANGE));
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(2.5),
                        e -> e != user && e.isAlive() && !spare.test(e))) {
                    Vec3 c = t.getBoundingBox().getCenter();
                    double along = c.subtract(eye).dot(look);
                    if (along < 0 || along > EXCALIBUR_RANGE) continue;
                    if (eye.add(look.scale(along)).distanceTo(c) > 2.5) continue;
                    t.hurtServer(level, level.damageSources().indirectMagic(user, user), EXCALIBUR_DAMAGE);
                }
                MagicFx.holyBeam(user, end, 40, color, 12f);   // a torrent of golden light, far broader than the Jeweled Sword's ribbon
                MagicFx.shockwave(level, user.position().add(0, 0.2, 0), 5f, color);
                for (int k = 1; k <= 8; k++) MagicFx.motes(level, eye.add(look.scale(EXCALIBUR_RANGE * k / 8)), 20, 1.2, 0.08, color);
                level.playSound(null, user, SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 3f, 0.6f);
                level.playSound(null, user, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2f, 1.4f);
            }
            case INVISIBLE_AIR -> {   // Strike Air: the sheath of wind let loose in a blast
                Vec3 eye = user.getEyePosition();
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, user.getBoundingBox().inflate(7),
                        e -> e != user && e.isAlive() && !spare.test(e))) {
                    Vec3 to = t.getBoundingBox().getCenter().subtract(eye);
                    if (to.length() > 7 || to.normalize().dot(look) < 0.6) continue;
                    t.hurtServer(level, level.damageSources().indirectMagic(user, user), STRIKE_AIR_DAMAGE);
                    com.fatemagecraft.magecraft.craft.SignatureCraft.shove(t, eye, 2.2, 0.5);
                }
                for (int k = 1; k <= 6; k++) MagicFx.sparks(level, eye.add(look.scale(k)), 14, 0.4 + k * 0.15, 0.3, 0.4 + k * 0.15, color);
                level.playSound(null, user, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 1.5f, 0.8f);
            }
        }
    }
}
