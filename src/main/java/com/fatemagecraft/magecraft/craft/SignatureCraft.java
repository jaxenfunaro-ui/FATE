package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Base for the Origin and elemental signature crafts (Phase 6): chanted with an Aria at a fixed base
 * cost, or released from a gem with Mystery {@code 1 + prana / 100}. An Origin craft only answers to
 * a magus whose Origin it is (TYPE-MOON wiki: an Origin "is the 'impulse' that pushes a being");
 * an elemental craft can be learnt by anyone but costs less for its element (see PranaService).
 */
public abstract class SignatureCraft extends Magecraft {
    private final float cost;
    private final @Nullable Origin origin;

    protected SignatureCraft(@Nullable Element element, @Nullable Origin origin, float cost, float inscriptionCost, Target target) {
        super(element, inscriptionCost, target);
        this.cost = cost;
        this.origin = origin;
    }

    /** The Origin this craft belongs to, or null for an elemental craft. */
    @Override
    public @Nullable Origin origin() { return origin; }

    @Override public boolean chantable() { return true; }
    @Override public float castCost(CastContext.Preview preview) { return cost; }

    @Override
    public void cast(CastContext ctx) {
        perform(ctx.caster(), ctx.level(), ctx.data(), ctx.mystery());
    }

    @Override
    public void discharge(JewelContext ctx) {
        MagusData data = ModAttachments.get(ctx.caster());
        if (origin != null && data.origin() != origin) {
            ctx.caster().sendSystemMessage(Component.translatable("message.fatemagecraft.origin_foreign",
                    Component.translatable(origin.translationKey())).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        perform(ctx.caster(), ctx.level(), data, 1f + ctx.prana() / 100f);
    }

    /** The craft's effect at potency {@code mystery}. */
    public abstract void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery);

    // ---- shared targeting --------------------------------------------------------------------

    /** The first living entity along the caster's line of sight within {@code range}, stopping at blocks. */
    public static @Nullable LivingEntity aimed(ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 end = aimEnd(caster, range);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(caster.level(), caster, eye, end,
                new AABB(eye, end).inflate(1.0), e -> e instanceof LivingEntity l && l.isAlive() && !e.isSpectator(), 0.3f);
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    /** Where the caster's line of sight meets a block, or {@code range} blocks out. */
    public static Vec3 aimEnd(ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 far = eye.add(caster.getViewVector(1f).scale(range));
        HitResult block = caster.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return block.getType() == HitResult.Type.MISS ? far : block.getLocation();
    }

    /** Living entities other than the caster within {@code radius} of {@code at}. */
    public static List<LivingEntity> around(ServerPlayer caster, Vec3 at, double radius) {
        return caster.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                e -> e != caster && e.isAlive() && !e.isSpectator() && e.position().distanceToSqr(at) <= radius * radius);
    }

    /** Living entities other than the caster in a cone of half-angle {@code degrees} out to {@code range}. */
    public static List<LivingEntity> cone(ServerPlayer caster, double range, double degrees) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getViewVector(1f);
        double cos = Math.cos(Math.toRadians(degrees));
        return around(caster, eye, range).stream().filter(e -> {
            Vec3 d = e.getBoundingBox().getCenter().subtract(eye);
            return d.lengthSqr() < 1e-4 || d.normalize().dot(look) >= cos;
        }).toList();
    }

    /** Pushes {@code e} away from {@code from} horizontally with {@code strength}, plus a lift. */
    public static void shove(Entity e, Vec3 from, double strength, double lift) {
        Vec3 d = e.position().subtract(from);
        Vec3 h = new Vec3(d.x, 0, d.z);
        h = h.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : h.normalize();
        e.push(h.x * strength, lift, h.z * strength);
        if (e instanceof ServerPlayer sp) sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
    }
}
