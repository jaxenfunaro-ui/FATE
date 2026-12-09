package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.field.SpatialTransfer;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Spatial Transportation (空間転移), "magecraft in the realm of Magic": the caster moves at once to the spot they look at,
 * but only within their own Workshop, the territory that is "like a part of" their body (see {@link SpatialTransfer}).
 * <p>
 * [gap-fill] Aimed at a block up to {@link #RANGE} away, landing on the first floor below it; the cost of 30 prana; it is
 * written only in ancient grimoires ("knowledge from the Age of Gods").
 */
public final class SpatialTransportation extends SignatureCraft {
    /** [gap-fill] How far the caster can look for a spot. */
    public static final double RANGE = 48;

    public SpatialTransportation() {
        super(null, null, 30f, 40f, Target.SELF);
    }

    /** [gap-fill] Within one's Hounouden, where it is "instant teleportation anywhere", it costs a third. */
    public static final float HOUNOUDEN_COST = 10f;

    @Override
    public float castCost(com.fatemagecraft.magecraft.CastContext.Preview preview) {
        return com.fatemagecraft.field.Hounouden.of(preview.caster()) != null ? HOUNOUDEN_COST : super.castCost(preview);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        BlockPos spot = spot(caster, level);
        SpatialTransfer.Refusal r = spot == null ? SpatialTransfer.Refusal.NO_ROOM : SpatialTransfer.transfer(caster, Vec3.atBottomCenterOf(spot));
        if (r != null) caster.sendSystemMessage(Component.translatable("message.fatemagecraft.spatial_transfer_"
                + r.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY), true);
    }

    /** Where the caster would stand: beside the face they look at, dropped to the floor below. */
    public static @Nullable BlockPos spot(ServerPlayer p, ServerLevel level) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getViewVector(1f).scale(RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos at = hit.getBlockPos().relative(hit.getDirection());
        for (int i = 0; i < 8 && level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty(); i++) at = at.below();
        return at;
    }
}
