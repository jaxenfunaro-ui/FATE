package com.fatemagecraft.util;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Server-side look raycasts used by aimed crafts and Mystic Codes. */
public final class Aim {
    private Aim() {}

    public record Hit(Vec3 location, @Nullable Entity entity) {}

    public static Hit trace(Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1f);
        Vec3 end = eye.add(look.scale(range));
        BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 blockHit = block.getLocation();
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(player, eye, blockHit,
                player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable(), eye.distanceToSqr(blockHit));
        return entity != null ? new Hit(entity.getLocation(), entity.getEntity()) : new Hit(blockHit, null);
    }
}
