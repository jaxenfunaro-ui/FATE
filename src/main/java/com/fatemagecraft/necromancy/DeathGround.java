package com.fatemagecraft.necromancy;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModTags;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Ground drenched by death (TYPE-MOON wiki, "Necromancy"): necromancers are "most attuned with areas
 * 'drenched by the deaths of human beings', choosing them for rituals and Magical Workshops", and
 * "the more violent the death, the more powerful those remaining senses become". Each level remembers,
 * chunk by chunk, how much death has soaked into the ground: every death adds to it, a human being's
 * {@link #HUMAN} times over and a violent one {@link #VIOLENT} times over, and it fades as the
 * "residual thoughts" do ({@link #HALF_LIFE}). Necromancy worked there gains Mystery
 * ({@link #mysteryFactor}). Gap-fills: the chunk as the area, every weight, the fading and the bonus.
 *
 * @param areas chunk key -> how drenched it was when last touched
 */
public record DeathGround(Map<String, Soak> areas) {
    public static final DeathGround EMPTY = new DeathGround(Map.of());

    public static final float HUMAN = 4f;
    public static final float VIOLENT = 2f;
    /** A week of game time halves what the ground remembers. */
    public static final long HALF_LIFE = 7 * 24000L;
    /** How drenched the ground must be to double a necromancer's Mystery. */
    public static final float FULL = 50f;

    /** @param score how drenched, @param at the game time it was last added to */
    public record Soak(float score, long at) {
        public static final Codec<Soak> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("score").forGetter(Soak::score),
                Codec.LONG.fieldOf("at").forGetter(Soak::at)
        ).apply(i, Soak::new));

        /** What is left of it at {@code now}. */
        public float at(long now) { return score * (float) Math.pow(0.5, Math.max(0, now - at) / (double) HALF_LIFE); }
    }

    public static final MapCodec<DeathGround> MAP_CODEC = Codec.unboundedMap(Codec.STRING, Soak.CODEC)
            .fieldOf("areas").xmap(DeathGround::new, DeathGround::areas);

    private static String key(BlockPos pos) { return Long.toString(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4)); }

    /** How drenched by death the ground at {@code pos} is now. */
    public static float drench(ServerLevel level, BlockPos pos) {
        Soak s = level.getData(ModAttachments.DEATH_GROUND).areas.get(key(pos));
        return s == null ? 0f : s.at(level.getGameTime());
    }

    /** Necromancy's Mystery here: up to double on ground soaked {@link #FULL} deep. */
    public static float mysteryFactor(ServerLevel level, BlockPos pos) {
        return 1f + Math.min(1f, drench(level, pos) / FULL);
    }

    /** "The deaths of human beings": players and the human folk, by entity tag. */
    public static boolean human(LivingEntity e) { return e instanceof Player || e.is(ModTags.HUMAN); }

    /** Killed by someone or blown apart, rather than a quiet death. */
    public static boolean violent(DamageSource src) { return src.getEntity() != null || src.is(DamageTypeTags.IS_EXPLOSION); }

    public static float weight(LivingEntity dead, DamageSource src) {
        return (human(dead) ? HUMAN : 1f) * (violent(src) ? VIOLENT : 1f);
    }

    /** A death soaks into the ground where it fell. */
    public static void record(ServerLevel level, LivingEntity dead, DamageSource src) {
        long now = level.getGameTime();
        Map<String, Soak> m = new HashMap<>();
        level.getData(ModAttachments.DEATH_GROUND).areas.forEach((k, s) -> {
            if (s.at(now) >= 0.05f) m.put(k, s);   // forgotten ground drops out of the save
        });
        String k = key(dead.blockPosition());
        Soak old = m.get(k);
        m.put(k, new Soak((old == null ? 0f : old.at(now)) + weight(dead, src), now));
        level.setData(ModAttachments.DEATH_GROUND, new DeathGround(Map.copyOf(m)));
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        // shortcut: LOWEST like the other death-cancellers (Avalon, the Puppet Body), so one of them may still cancel after this records
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onDeath(LivingDeathEvent event) {
            if (!(event.getEntity().level() instanceof ServerLevel level)) return;
            record(level, event.getEntity(), event.getSource());
            RaisedDead.remember(level, event.getEntity());
            Psychoscopy.leave(level, event.getEntity(), event.getSource());
            CrestPlunder.remember(level, event.getEntity());
        }
    }
}
