package com.fatemagecraft.projection;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magecraft.craft.Projection;
import com.fatemagecraft.magus.Element;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Rho Aias (熾天覆う七つの円環): Archer's projection of Ajax's shield, a flower of seven petals of
 * light, each petal as strong as a fortress wall, made to stop thrown and fired weapons (TYPE-MOON
 * wiki). Only a Tracer can hold its image. It costs 2.5x a Projection, drains prana while it is held up, and each petal that breaks
 * hurts the arm holding it. Outside Unlimited Blade Works it opens with four petals; inside, all
 * seven (the approved Phase 9 design; the numbers are a gap-fill). The shield lasts while the hand that holds it stays open (empty).
 */
public final class RhoAias extends Magecraft {
    public static final float COST = Projection.BASE_COST * 2.5f;

    public RhoAias() {
        super(Element.SWORD, COST, Target.SELF);
    }

    @Override public boolean chantable() { return true; }
    @Override public float castCost(CastContext.Preview preview) { return COST; }

    @Override
    public void cast(CastContext ctx) {
        open(ctx.caster(), ctx.data());
    }

    @Override
    public void discharge(JewelContext ctx) {
        open(ctx.caster(), ModAttachments.get(ctx.caster()));
    }

    /** Raises the shield in front of the caster. Returns it, or null when the caster cannot Trace. */
    public static RhoAiasEntity open(ServerPlayer caster, MagusData data) {
        if (!data.canTrace()) {
            caster.sendOverlayMessage(Component.translatable("message.fatemagecraft.rho_aias_foreign").withStyle(ChatFormatting.GRAY));
            return null;
        }
        return RhoAiasEntity.raise(caster, petals(caster));
    }

    /** Petals the shield opens with. */
    public static int petals(ServerPlayer caster) {
        return 4;   // shortcut: Unlimited Blade Works (next stage) raises this to 7 inside the marble
    }
}
