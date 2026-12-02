package com.fatemagecraft.vampire;

import com.fatemagecraft.church.SeventhScriptureItem;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEntities;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Michael Roa's reincarnation, kept on the overworld: whether he walks, waits to wake in a new
 * host, or has been ended by the Seventh Holy Scripture for good. Canon has him reborn as a child
 * who wakes years later; here he wakes in a villager after {@value #WAIT} ticks (a gap-fill), and
 * the first awakening comes by chance on a night near a village.
 *
 * @param phase see {@link Phase}
 * @param ticks ticks left before the next awakening, while {@link Phase#WAITING}
 */
public record RoaCycle(Phase phase, int ticks) {
    public enum Phase { UNBORN, WALKING, WAITING, ENDED }

    public static final RoaCycle UNBORN = new RoaCycle(Phase.UNBORN, 0);
    /** A day and a night between a death and the next awakening. */
    public static final int WAIT = 24000;
    /** Chance each night-time minute, per player near villagers, that he first wakes. */
    public static final int FIRST_ODDS = 400;

    public static final MapCodec<RoaCycle> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.xmap(Phase::valueOf, Phase::name).optionalFieldOf("phase", Phase.UNBORN).forGetter(RoaCycle::phase),
            Codec.INT.optionalFieldOf("ticks", 0).forGetter(RoaCycle::ticks)
    ).apply(i, RoaCycle::new));

    public static RoaCycle of(ServerLevel any) { return overworld(any).getData(ModAttachments.ROA); }

    private static ServerLevel overworld(ServerLevel any) { return any.getServer().overworld(); }

    private static void set(ServerLevel any, RoaCycle c) { overworld(any).setData(ModAttachments.ROA, c); }

    /** He died. Unless the Scripture dispersed his soul, he will wake again. */
    public static void died(ServerLevel level, MichaelRoa roa) {
        boolean dispersed = roa.entityTags().contains(SeventhScriptureItem.DISPERSED);
        set(level, dispersed ? new RoaCycle(Phase.ENDED, 0) : new RoaCycle(Phase.WAITING, WAIT));
        Component news = Component.translatable(dispersed ? "message.fatemagecraft.roa_ended" : "message.fatemagecraft.roa_reincarnates")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.sendSystemMessage(news);
    }

    /** Each second on the overworld: count down a reincarnation, or wait for the first awakening. */
    public static void second(ServerLevel overworld) {
        RoaCycle c = of(overworld);
        switch (c.phase) {
            case WAITING -> {
                if (c.ticks > 20) set(overworld, new RoaCycle(Phase.WAITING, c.ticks - 20));
                else if (awaken(overworld, overworld.getEntities(EntityTypeTest.forClass(Villager.class), v -> true)) != null)
                    for (ServerPlayer p : overworld.getServer().getPlayerList().getPlayers())
                        p.sendSystemMessage(Component.translatable("message.fatemagecraft.roa_wakes").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            }
            case UNBORN -> {
                if (overworld.isBrightOutside() || overworld.getGameTime() % 1200 != 0) return;
                for (ServerPlayer p : overworld.players()) {
                    if (p.getRandom().nextInt(FIRST_ODDS) != 0) continue;
                    var near = overworld.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(64));
                    if (awaken(overworld, near) != null) return;
                }
            }
            default -> {}
        }
    }

    /** The Serpent wakes in one of these villagers; null with none to take. */
    public static @Nullable MichaelRoa awaken(ServerLevel level, List<? extends Villager> hosts) {
        RoaCycle c = of(level);
        if (c.phase == Phase.ENDED || c.phase == Phase.WALKING || hosts.isEmpty()) return null;
        Villager host = hosts.get(level.getRandom().nextInt(hosts.size()));
        if (!(host.level() instanceof ServerLevel hl)) return null;
        MichaelRoa roa = ModEntities.MICHAEL_ROA.get().create(hl, EntitySpawnReason.CONVERSION);
        if (roa == null) return null;
        roa.snapTo(host.getX(), host.getY(), host.getZ(), host.getYRot(), 0);
        com.fatemagecraft.vfx.MagicFx.motes(hl, host.position().add(0, 1, 0), 30, 0.4, 0.03, 0x8A0F1E);
        host.discard();
        hl.addFreshEntity(roa);
        set(level, new RoaCycle(Phase.WALKING, 0));
        return roa;
    }
}
