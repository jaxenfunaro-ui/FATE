package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rokudou Kyoukai (六道境界), Souren Araya's personal Bounded Field (TYPE-MOON wiki, "Souren Araya"): "a three
 * layered Bounded Field that completely surrounds his person and hides his presence". Those who enter the perimeter
 * of the outer field are "completely frozen in place in accordance with his Origin of 'Stillness'". It "is mobile,
 * something normally impossible", so "he can freely use it as a weapon"; it is "constantly crumbling with the passage
 * of time" and takes him time to recreate. He calls Fugu (不倶), Kongou (金剛), Dakatsu (蛇蝎), Taiten (戴天),
 * Chougyou (頂経), Ouken (王顕) when he uses it.
 * <p>
 * The three layers stand around the caster and follow them. Whatever living thing stands within the outermost layer
 * left is held as {@link Stillness} holds it, and the caster is hidden as a People-Clearing field hides those inside
 * (see {@code BoundedFieldBlockEntity.concealed}). The layers fall from the outside in.
 * <p>
 * [gap-fill] Only a magus whose Origin is Stillness can cast it (canon ties it to his Origin, and names no one else
 * who learnt it); the radii {@link #RADII}; each layer lasting {@link #LAYER_TICKS}; the {@link #RECAST_TICKS} before
 * it can be raised again; the cost of 45 prana; the layers falling outermost first.
 */
public final class RokudouKyoukai extends SignatureCraft {
    /** [gap-fill] The inner, middle and outer layers' radii, in blocks. */
    public static final double[] RADII = {2, 3.5, 5};
    /** [gap-fill] How long each layer stands, and how long the field takes to recreate once it is gone. */
    public static final int LAYER_TICKS = 400, RECAST_TICKS = 1200;
    public static final int COLOR = 0x8FA8C8;

    // shortcut: when each field was raised lives in memory; a restart drops the field and its recast delay
    private static final Map<UUID, Long> RAISED = new ConcurrentHashMap<>();

    public RokudouKyoukai() {
        super(null, Origin.STAGNATION, 45f, 40f, Target.SELF);
    }

    /** How many layers still stand at {@code now}. */
    public static int layers(Player p, long now) {
        Long raised = RAISED.get(p.getUUID());
        return raised == null ? 0 : layers(raised, now);
    }

    /** How many layers of a field raised at {@code raised} still stand at {@code now} (also Souren Araya's own, {@code field.SourenAraya}). */
    public static int layers(long raised, long now) {
        return (int) Math.clamp(RADII.length - (now - raised) / LAYER_TICKS, 0, RADII.length);
    }

    /** The outermost standing layer's radius; 0 with no field. */
    public static double radius(Player p, long now) {
        int n = layers(p, now);
        return n == 0 ? 0 : RADII[n - 1];
    }

    /** Whether the field can be raised: none stands and the last has been recreated. */
    public static boolean ready(Player p, long now) {
        Long raised = RAISED.get(p.getUUID());
        return raised == null || now >= raised + (long) RADII.length * LAYER_TICKS + RECAST_TICKS;
    }

    /** True if {@code target} is a caster hidden by their field from a {@code seeker} outside it. */
    public static boolean hides(Level level, Vec3 target, Vec3 seeker) {
        long now = level.getGameTime();
        for (UUID id : RAISED.keySet()) {
            Player c = level.getPlayerByUUID(id);
            if (c == null || c.position().distanceToSqr(target) > 0.01) continue;
            double r = radius(c, now);
            if (r > 0 && c.position().distanceToSqr(seeker) > r * r) return true;
        }
        return false;
    }

    private static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.rokudou_kyoukai_" + key, args).withStyle(ChatFormatting.GRAY), true);
    }

    /** Raises the three layers at {@code now}; false while one stands or is still being recreated. */
    public static boolean raise(ServerPlayer caster, ServerLevel level, long now) {
        if (!ready(caster, now)) {
            say(caster, "recreating");
            return false;
        }
        RAISED.put(caster.getUUID(), now);
        say(caster, "chant");
        MagicFx.shockwave(level, caster.position().add(0, 0.1, 0), (float) RADII[RADII.length - 1], COLOR);
        level.playSound(null, caster, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 0.5f);
        return true;
    }

    /** One tick of a standing field: hold what is inside, draw the rings, and let a layer fall when its time is up. */
    public static void tick(ServerPlayer p, long now) {
        Long raised = RAISED.get(p.getUUID());
        if (raised == null) return;
        if (ready(p, now)) { RAISED.remove(p.getUUID()); return; }
        ServerLevel level = p.level();
        int n = layers(p, now);
        if (now > raised && (now - raised) % LAYER_TICKS == 0 && (now - raised) / LAYER_TICKS <= RADII.length) {
            say(p, n == 0 ? "gone" : "crumble", n);
            MagicFx.shards(level, p.position().add(0, 0.2, 0), 14, 0.18, COLOR);
            level.playSound(null, p, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 0.6f);
        }
        if (n == 0) return;
        for (LivingEntity e : around(p, p.position(), RADII[n - 1])) Stillness.hold(e, 10);
        if (now % 5 == 0) rings(level, p.position(), n);
    }

    /** One ring of motes for each of the {@code n} layers left, around {@code c}. */
    public static void rings(ServerLevel level, Vec3 c, int n) {
        for (int i = 0; i < n; i++) {
            int motes = (int) (6 + RADII[i] * 3);
            for (int k = 0; k < motes; k++) {
                double a = Math.PI * 2 * k / motes;
                MagicFx.motes(level, c.add(Math.cos(a) * RADII[i], 0.2 + i * 0.6, Math.sin(a) * RADII[i]), 1, 0.05, 0.01, COLOR);
            }
        }
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        raise(caster, level, level.getGameTime());
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onPlayerTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p) tick(p, p.level().getGameTime());
        }
    }
}
