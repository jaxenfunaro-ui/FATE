package com.fatemagecraft.field;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.association.SealingDesignation;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hounouden Rokujyuyonshou (奉納殿六十四層), "The 64 Layers of the Hounou Temple": Souren Araya's Bounded Field "that
 * completely surrounds his Magical Workshop", the Ogawa Apartment (TYPE-MOON wiki, "Souren Araya"). The building "can be
 * called the embodiment of his internal world, very similar to the concept of a Reality Marble"; Touko says it "has left
 * the realm of magecraft and has already breached into the realm of Magic".
 * <p>
 * Making it: "he collected 64 families and led them to 64 different types of death, symbolizing the 64 hexagrams", which
 * condensed into the eight trigrams, the four phenomena, and yin and yang, the Ryougi. Here a claimed Workshop counts the
 * deaths of living things within its bounds ({@link WorkshopBlockEntity#deaths()}, saved with it); its owner is shown each
 * stage ({@link #STAGES}) and at {@link #DEATHS} it becomes Hounouden. Such dark magecraft brings a Sealing Designation.
 * <p>
 * Within it its owner has "instant teleportation anywhere within his Bounded Field" ({@link SpatialTransfer#territory},
 * widened), "omniscience of any occurrences within the building" ({@link #sense}, {@link Events}), and "the ability to crush
 * space itself, Shuku (肅)" ({@code magecraft.craft.Shuku}). Touko "feels as if she is inside Araya's body", and when
 * Shiki cut his barrier he suffered "pain from inside as the Ogawa Apartment is linked to his body": any of the owner's
 * fields inside it that is cut or broken hurts him ({@link Isolation#pain}).
 * <p>
 * [gap-fill] Any {@link #DEATHS} deaths of living things count, not 64 families: canon's "64 different types of death"
 * cannot be told apart in game, so deaths are counted plainly. The owner's own death does not count. The stage thresholds
 * {@link #STAGES}. Omniscience reports players and hostile mobs (whom an ALARM field also counts as intruders): their
 * entering with where, their blows and their deaths, and marks them glowing while inside, as ALARM marks them; it works
 * while the owner stands anywhere inside. The pain is step 2's {@link Isolation#PAIN}.
 */
public final class Hounouden {
    private Hounouden() {}

    /** 64 deaths, for the 64 hexagrams. */
    public static final int DEATHS = 64;
    /**
     * [gap-fill] The count at which each stage is shown: the hexagrams gathering, the eight trigrams, the four phenomena,
     * the Ryougi (yin and yang), the last being Hounouden itself.
     */
    public static final int[] STAGES = {16, 32, 48, DEATHS};
    private static final String[] STAGE_KEYS = {"hexagrams", "trigrams", "phenomena", "ryougi"};
    public static final int YANG = 0xF2F2F2, YIN = 0x0E0E12, GLYPH = 0xC9B27A;

    /** A death at {@code pos}: counted by every claimed Workshop holding it, short of Hounouden. */
    public static void death(ServerLevel level, BlockPos pos, @Nullable UUID dead) {
        for (WorkshopBlockEntity w : FieldRegistry.workshops(level)) {
            if (w.isRemoved() || w.owner() == null || w.owner().equals(dead) || w.hounouden() || !w.contains(pos) || !w.isActive()) continue;
            int n = w.deaths() + 1;
            w.setDeaths(n);
            for (int i = 0; i < STAGES.length; i++) if (n == STAGES[i]) stage(level, w, i);
        }
    }

    private static void stage(ServerLevel level, WorkshopBlockEntity w, int i) {
        Vec3 core = Vec3.atCenterOf(w.getBlockPos()).add(0, 1, 0);
        MagicFx.glyphs(level, core, 12 + i * 8, 0.8 + i * 0.4, GLYPH);   // a hexagram's lines over the core
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(w.owner());
        if (owner != null) owner.sendSystemMessage(Component.translatable("message.fatemagecraft.hounouden_" + STAGE_KEYS[i])
                .withStyle(ChatFormatting.DARK_PURPLE));
        if (i < STAGES.length - 1) return;
        ring(level, Vec3.atCenterOf(w.getBlockPos()).add(0, 0.2, 0), w.radius());
        level.playSound(null, w.getBlockPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5f, 0.5f);
        // shortcut: an owner offline at the 64th death is not designated; upgrade if offline owners matter
        if (owner != null && !SealingDesignation.designated(owner)) SealingDesignation.designate(owner);
    }

    /** The black-and-white ring of yin and yang over the whole Workshop, with its two eyes. */
    public static void ring(ServerLevel level, Vec3 c, double r) {
        int n = (int) (24 + r * 4);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            MagicFx.motes(level, c.add(Math.cos(a) * r, 0, Math.sin(a) * r), 1, 0.05, 0.005, a < Math.PI ? YANG : YIN);
        }
        // the S between the halves, and each half's eye of the other colour
        for (int i = 0; i <= 12; i++) {
            double t = Math.PI * i / 12, s = r / 2;
            MagicFx.motes(level, c.add(s - Math.cos(t) * s, 0, Math.sin(t) * s), 1, 0.05, 0.005, YANG);
            MagicFx.motes(level, c.add(-s + Math.cos(t) * s, 0, -Math.sin(t) * s), 1, 0.05, 0.005, YIN);
        }
        MagicFx.motes(level, c.add(r / 2, 0, -r / 4), 6, 0.3, 0.01, YIN);
        MagicFx.motes(level, c.add(-r / 2, 0, r / 4), 6, 0.3, 0.01, YANG);
        MagicFx.shockwave(level, c, (float) r, YANG);
    }

    /** The owner's own Hounouden they stand in, or null. */
    public static @Nullable WorkshopBlockEntity of(Player owner) {
        WorkshopBlockEntity w = WorkshopService.inside(owner);
        return w != null && w.hounouden() ? w : null;
    }

    /** The Hounouden holding {@code pos} whose owner stands in it, or null. */
    private static @Nullable ServerPlayer watcher(ServerLevel level, BlockPos pos) {
        for (WorkshopBlockEntity w : FieldRegistry.workshops(level)) {
            if (w.isRemoved() || !w.hounouden() || w.owner() == null || !w.contains(pos)) continue;
            ServerPlayer o = level.getServer().getPlayerList().getPlayer(w.owner());
            if (o != null && of(o) == w) return o;
        }
        return null;
    }

    private static boolean watched(LivingEntity e, UUID owner) {
        return e.isAlive() && !e.isSpectator() && !e.getUUID().equals(owner) && (e instanceof Player || e instanceof Enemy);
    }

    // shortcut: who was already inside lives in memory per owner; a restart re-announces them once
    private static final Map<UUID, Set<UUID>> INSIDE = new ConcurrentHashMap<>();

    /**
     * One second of omniscience for {@code owner} in their Hounouden {@code w}: everyone watched inside glows, and each
     * newcomer is told with where they stand. Returns the newcomers. Public for tests.
     */
    public static List<LivingEntity> sense(ServerPlayer owner, WorkshopBlockEntity w) {
        ServerLevel level = (ServerLevel) owner.level();
        BlockPos c = w.getBlockPos();
        int r = w.radius(), y = w.wilderness() ? WorkshopBlockEntity.WILD_HEIGHT : WorkshopBlockEntity.HEIGHT;
        Set<UUID> before = INSIDE.getOrDefault(owner.getUUID(), Set.of()), now = new HashSet<>();
        List<LivingEntity> come = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c).inflate(r, y, r),
                e -> watched(e, owner.getUUID()) && w.contains(e.blockPosition()))) {
            now.add(e.getUUID());
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false, true));
            if (before.contains(e.getUUID())) continue;
            come.add(e);
            BlockPos p = e.blockPosition();
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.hounouden_enter", e.getDisplayName(),
                    p.getX() + ", " + p.getY() + ", " + p.getZ()).withStyle(ChatFormatting.GOLD), true);
        }
        INSIDE.put(owner.getUUID(), now);
        return come;
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onPlayerTick(PlayerTickEvent.Post event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
            WorkshopBlockEntity w = of(p);
            if (w != null) sense(p, w);
            else INSIDE.remove(p.getUUID());
        }

        @SubscribeEvent
        public static void onDeath(LivingDeathEvent event) {
            LivingEntity e = event.getEntity();
            if (!(e.level() instanceof ServerLevel level)) return;
            ServerPlayer o = watcher(level, e.blockPosition());
            if (o != null && watched(e, o.getUUID()))
                o.sendSystemMessage(Component.translatable("message.fatemagecraft.hounouden_death", e.getDisplayName())
                        .withStyle(ChatFormatting.GOLD), true);
            death(level, e.blockPosition(), e.getUUID());
        }

        @SubscribeEvent
        public static void onIncomingDamage(LivingIncomingDamageEvent event) {
            if (!(event.getSource().getEntity() instanceof LivingEntity a) || !(a.level() instanceof ServerLevel level)) return;
            ServerPlayer o = watcher(level, a.blockPosition());
            if (o != null && watched(a, o.getUUID()))
                o.sendSystemMessage(Component.translatable("message.fatemagecraft.hounouden_attack", a.getDisplayName(),
                        event.getEntity().getDisplayName()).withStyle(ChatFormatting.GOLD), true);
        }
    }
}
