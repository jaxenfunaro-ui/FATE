package com.fatemagecraft.association;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * The campus's Bounded Field (TYPE-MOON wiki, "Clock Tower": Campus): it "looks like a normal old
 * university on the outside, due to Bounded Fields mystically and psychologically protecting it
 * against people ... preventing passers-by from carelessly walking in". Gap-fill: someone with no
 * awakened circuits who walks onto the grounds is turned dizzy and slow, with the urge to leave.
 */
public final class Campus {
    private Campus() {}

    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "clock_tower"));
    public static final int CHECK_TICKS = 40;

    /** Whom the field turns away: anyone who is not a magus. */
    public static boolean repels(com.fatemagecraft.magus.MagusData d) {
        return !d.isAwakened();
    }

    public static boolean onGrounds(ServerPlayer p) {
        return p.level().structureManager().getStructureWithPieceAt(p.blockPosition(), h -> h.is(KEY)).isValid();
    }

    public static void tick(ServerPlayer p) {
        if (p.tickCount % CHECK_TICKS != 0 || p.isCreative() || p.isSpectator() || !repels(ModAttachments.get(p)) || !onGrounds(p)) return;
        p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false));
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.campus_repels").withStyle(ChatFormatting.GRAY));
    }
}
