package com.fatemagecraft.necromancy;

import com.fatemagecraft.association.Enforcer;
import com.fatemagecraft.item.MagicCrestItem;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Plundering Magic Crests (TYPE-MOON wiki, "Kairi Sisigou"): "he normally wanders from battlefield to
 * battlefield recovering the corpses of Magi and plundering their Magic Crests". A slain heretic magus
 * already leaves its crest, and so does a player who dies where the world does not keep inventories.
 * {@link Plunder} takes the rest from a magus's fresh body ({@link RaisedDead#FRESH}): an Enforcer's crest,
 * and a slain player's where the world keeps inventories, if the plunderer could have harmed them. The
 * player loses it as they would by dying, and the plunderer holds it to graft as any crest is grafted.
 * Gap-fills: that Enforcers carry crests and their tier, the reach, and the rule for players.
 */
public final class CrestPlunder {
    private CrestPlunder() {}

    public static final String ENFORCER_LINEAGE = "Enforcer";
    public static final int ENFORCER_MAX_TIER = 3;

    /** A magus's body with its crest still in it; {@code player} is set for a slain player. */
    public record Body(Vec3 pos, long at, @Nullable UUID player, MagicCrest crest, Component name) {}

    // shortcut: in memory only, like fresh corpses; a restart loses the last half-minute's bodies
    private static final Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, List<Body>> BODIES = new ConcurrentHashMap<>();

    private static void keep(ServerLevel level, Body b) {
        List<Body> l = BODIES.computeIfAbsent(level.dimension(), k -> new java.util.concurrent.CopyOnWriteArrayList<>());
        l.removeIf(o -> level.getGameTime() - o.at > RaisedDead.FRESH);
        l.add(b);
    }

    /** Remembers a magus's body whose crest did not fall from it (called on every death, from DeathGround). */
    public static void remember(ServerLevel level, LivingEntity dead) {
        if (dead instanceof Enforcer)
            keep(level, new Body(dead.position(), level.getGameTime(), null,
                    new MagicCrest(1 + level.getRandom().nextInt(ENFORCER_MAX_TIER), ENFORCER_LINEAGE, List.of(), 0), dead.getName()));
        else if (dead instanceof ServerPlayer p && level.getGameRules().get(GameRules.KEEP_INVENTORY))
            rememberPlayer(level, p);
    }

    /** A slain player's body, crest and all (their crest stays with them where inventories are kept). */
    public static void rememberPlayer(ServerLevel level, ServerPlayer p) {
        ModAttachments.get(p).crest().ifPresent(c -> keep(level, new Body(p.position(), level.getGameTime(), p.getUUID(), c, p.getName())));
    }

    /** The freshest body within reach of {@code at}, taken, or null. */
    private static @Nullable Body take(ServerLevel level, Vec3 at) {
        List<Body> l = BODIES.get(level.dimension());
        if (l == null) return null;
        long now = level.getGameTime();
        Body best = null;
        for (Body b : l)
            if (now - b.at <= RaisedDead.FRESH && b.pos.distanceToSqr(at) <= RaisedDead.REACH * RaisedDead.REACH && (best == null || b.at > best.at)) best = b;
        if (best != null) l.remove(best);
        return best;
    }

    public static final class Plunder extends SignatureCraft {
        public Plunder() { super(null, null, 15f, 15f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            Body b = take(level, caster.position());
            if (b == null) { say(caster, "message.fatemagecraft.plunder_none"); return; }
            ServerPlayer bearer = null;
            if (b.player != null) {
                ServerPlayer victim = level.getServer().getPlayerList().getPlayer(b.player);
                MagusData vd = victim == null ? null : ModAttachments.get(victim);
                if (vd == null || !Objects.equals(vd.crest().orElse(null), b.crest)) { say(caster, "message.fatemagecraft.plunder_gone", b.name); return; }
                if (!caster.canHarmPlayer(victim)) { say(caster, "message.fatemagecraft.plunder_forbidden", b.name); return; }
                vd.setCrest(null);
                bearer = victim;
                MagusSync.sendNow(victim);
                victim.sendSystemMessage(Component.translatable("message.fatemagecraft.plunder_victim", caster.getName(), b.crest.lineage())
                        .withStyle(ChatFormatting.DARK_RED));
            }
            var loot = bearer != null ? MagicCrestItem.of(b.crest, bearer) : MagicCrestItem.of(b.crest);
            if (!caster.getInventory().add(loot)) caster.spawnAtLocation(level, loot);
            MagicFx.puff(level, net.minecraft.core.particles.ParticleTypes.SOUL, b.pos.add(0, 0.5, 0), 10, 0.3, 0.02);
            MagicFx.stream(level, MagicFx.mote(0xB06CF0), b.pos.add(0, 0.6, 0), caster.getEyePosition(), 1);
            level.playSound(null, caster.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 0.5f);
            say(caster, "message.fatemagecraft.plunder_taken", b.crest.lineage(), b.crest.tier(), b.name);
        }

        private static void say(ServerPlayer p, String key, Object... args) {
            p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.DARK_GREEN), true);
        }
    }
}
