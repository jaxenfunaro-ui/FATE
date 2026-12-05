package com.fatemagecraft.association;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.network.VfxPayload;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * The branch chapters' observation spheres at work (TYPE-MOON wiki, "Clock Tower": branches exist
 * "to help enforce magecraft copyright", each "fitted with their own limited Mystic Codes connected
 * to major Ley Lines", Singapore's being the "Limited Mystic Code Observational Sphere Luxcarta").
 * A patented formula chanted by anyone but its holder within {@value #RADIUS} blocks of a branch
 * chapter, or of the Clock Tower itself, is observed: the holder is owed a royalty and told, and the
 * chanter is marked as the sphere's gaze falls on them. A chant nowhere near one goes unseen and
 * owes nothing. Gap-fills: that every branch's sphere watches like Luxcarta, the Clock Tower's own
 * watch, the radius, and royalties being owed only for observed chants.
 */
public final class Luxcarta {
    private Luxcarta() {}

    /** How far a sphere sees, in blocks. */
    public static final int RADIUS = 256;
    private static final int GAZE = 0x8FD4FF;

    /** A chant has gone through: royalties if a sphere saw it. */
    public static void onChant(ServerPlayer user, Identifier craft) {
        var patent = Patents.registry(user).patents().get(craft.toString());
        if (patent == null || patent.owner().equals(user.getUUID())) return;   // only a licensed formula, chanted by another, is looked for
        onChant(user, craft, observer(user.level(), user.blockPosition()));
    }

    /** As {@link #onChant(ServerPlayer, Identifier)}, the observing branch (if any) already found. */
    public static boolean onChant(ServerPlayer user, Identifier craft, Optional<BlockPos> branch) {
        var patent = Patents.registry(user).patents().get(craft.toString());
        if (patent == null || patent.owner().equals(user.getUUID()) || branch.isEmpty()) return false;
        Patents.onUse(user, craft);
        MagicFx.eye(VfxPayload.Kind.MARK, user, GAZE, 1.2f, 40);
        MagicFx.glyphs(user.level(), user.position().add(0, 2.2, 0), 6, 0.6, GAZE);
        Magecraft mc = ModMagecraft.get(craft);
        Component name = mc == null ? Component.literal(craft.toString()) : mc.displayName();
        user.sendOverlayMessage(Component.translatable("message.fatemagecraft.luxcarta_observed", name).withStyle(ChatFormatting.AQUA));
        ServerPlayer holder = user.level().getServer().getPlayerList().getPlayer(patent.owner());
        if (holder != null) holder.sendSystemMessage(Component.translatable("message.fatemagecraft.luxcarta_report",
                user.getName(), name, branch.get().getX(), branch.get().getZ()).withStyle(ChatFormatting.GRAY));
        return true;
    }

    /** The nearest branch chapter or Clock Tower within {@value #RADIUS} blocks of {@code pos}. */
    public static Optional<BlockPos> observer(ServerLevel level, BlockPos pos) {
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var watch = HolderSet.direct(java.util.stream.Stream.of("branch_chapter", "clock_tower")
                .map(n -> structures.get(ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, n))))
                .flatMap(Optional::stream).toList());
        if (watch.size() == 0) return Optional.empty();
        var hit = level.getChunkSource().getGenerator().findNearestMapStructure(level, watch, pos, RADIUS / 16, false);
        return hit == null || !hit.getFirst().closerThan(new BlockPos(pos.getX(), hit.getFirst().getY(), pos.getZ()), RADIUS)
                ? Optional.empty() : Optional.of(hit.getFirst());
    }
}
