package com.fatemagecraft.association;

import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.projection.ProjectionRegistry;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Sealing Designation (TYPE-MOON wiki, "Mage's Association"): "edicts handed down by the Mage's
 * Association to maintain and protect special Magecraft abilities which cannot be acquired through
 * study"; the Carillon Observatory decides them and "a giant bell hanging in the Observatory rings
 * whenever a Sealing Designation is dealt". Designees go one of two ways: Hermits, secluded, "are
 * normally left alone by the Association ... only kept under surveillance"; Philosophers keep
 * acting and are hunted by Enforcers. "Every now and then, a Sealing Designee is able to have their
 * seal lifted in exchange for agreeing to contribute to the Mage's Association."
 *
 * <p>Gap-fills: the gifts that count ({@link #gifts}: a Reality Marble, Mystic Eyes of Gold rank or
 * above, a crest at its last tier) and needing {@link #GIFTS} of them; a Hermit is a designee in
 * their own Workshop, anyone else a Philosopher; a Philosopher has a {@link #PURSUIT_CHANCE} chance
 * each {@link #CHECK_TICKS} ticks of drawing {@link #SQUAD} Enforcers; contributing
 * {@link #REVOKE_FEE} emeralds at a clerk lifts the seal.
 */
public final class SealingDesignation {
    private SealingDesignation() {}

    public static final int GIFTS = 2, CHECK_TICKS = 1200, SQUAD = 2, REVOKE_FEE = 48;
    public static final float PURSUIT_CHANCE = 0.25f;

    /** How many abilities beyond study this magus holds. */
    public static int gifts(ServerPlayer p) {
        var d = ModAttachments.get(p);
        int n = 0;
        if (d.knows(ProjectionRegistry.UBW_CRAFT.get().id())) n++;
        var eye = p.getData(ModAttachments.EYES).eye();
        if (eye.getItem() instanceof MysticEyeItem item && item.type().rank().ordinal() >= MysticEyeType.Rank.GOLD.ordinal()) n++;
        if (d.crest().map(MagicCrest::tier).orElse(0) >= MagicCrest.MAX_TIER) n++;
        return n;
    }

    public static boolean designated(ServerPlayer p) {
        return Admission.state(p).designated();
    }

    public static boolean hermit(ServerPlayer p) {
        return com.fatemagecraft.field.WorkshopService.inside(p) != null;
    }

    /** The periodic check: designates the newly outstanding, and sends Enforcers after Philosophers. */
    public static void tick(ServerPlayer p) {
        if (p.tickCount % CHECK_TICKS != 0 || !ModAttachments.get(p).isAwakened()) return;
        if (!designated(p)) {
            if (gifts(p) >= GIFTS) designate(p);
        } else if (!hermit(p) && p.getRandom().nextFloat() < PURSUIT_CHANCE) dispatch(p);
    }

    public static void designate(ServerPlayer p) {
        p.setData(ModAttachments.ASSOCIATION, Admission.state(p).withDesignated(true));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 2f, 0.4f);
        com.fatemagecraft.vfx.MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 6f, 0x8A1A1E);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.designated").withStyle(ChatFormatting.DARK_RED));
    }

    /** Sends a squad of Enforcers to arrive from a distance. Returns how many came. */
    public static int dispatch(ServerPlayer p) {
        ServerLevel level = p.level();
        int sent = 0;
        for (int i = 0; i < SQUAD; i++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            int x = (int) (p.getX() + Math.cos(a) * 20), z = (int) (p.getZ() + Math.sin(a) * 20);
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            var e = ModEntities.ENFORCER.get().create(level, EntitySpawnReason.EVENT);
            if (e == null) continue;
            e.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            e.setTarget(p);
            level.addFreshEntity(e);
            sent++;
        }
        if (sent > 0) p.sendSystemMessage(Component.translatable("message.fatemagecraft.enforcers_come").withStyle(ChatFormatting.RED));
        return sent;
    }

    /** At a clerk: a designee is offered only the lifting of their seal. */
    public static void offer(ServerPlayer p) {
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.designee_at_desk").withStyle(ChatFormatting.DARK_RED));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.revoke_offer", fee(p))
                .withStyle(s -> s.withColor(ChatFormatting.YELLOW).withClickEvent(new ClickEvent.RunCommand("/magus revoke"))));
    }

    /** The contribution asked: half at the Carillon Observatory itself, where seals are decided. */
    public static int fee(ServerPlayer p) {
        return AlbionTomb.atObservatory(p) ? REVOKE_FEE / 2 : REVOKE_FEE;
    }

    public static boolean revoke(ServerPlayer p) {
        String fail = !designated(p) ? "message.fatemagecraft.revoke_not_designated"
                : !Enrollment.nearClerk(p) ? "message.fatemagecraft.enroll_no_clerk"
                : !p.hasInfiniteMaterials() && Patents.count(p) < fee(p) ? "message.fatemagecraft.revoke_fee" : null;
        if (fail != null) {
            p.sendSystemMessage(Component.translatable(fail, fee(p)).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!p.hasInfiniteMaterials()) Patents.pay(p, fee(p));
        p.setData(ModAttachments.ASSOCIATION, Admission.state(p).withDesignated(false));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1f, 1.4f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.revoked").withStyle(ChatFormatting.GOLD));
        return true;
    }
}
