package com.fatemagecraft.magic.third;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.alchemy.Homunculus;
import com.fatemagecraft.association.Admission;
import com.fatemagecraft.association.MagusRank;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.grail.BlackMudBlock;
import com.fatemagecraft.grail.ServantEntity;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magic.MagicService;
import com.fatemagecraft.magic.Magicians;
import com.fatemagecraft.magic.TrueMagic;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The Third Magic, Heaven's Feel, the Materialization of the Soul (Grail War step 15). TYPE-MOON wiki ("Third Magic",
 * "Heaven's Feel", "Lesser Grail", "Dress of Heaven", "Einzbern"): the Third "materializes the soul", making it a
 * perfect, self-sustaining being "that can sustain itself without a body"; a materialised soul is "an inexhaustible
 * source of magical energy" and outlives the death of the flesh. It was lost with Justeaze Lizrich von Einzbern; the
 * Einzbern built homunculi and the Holy Grail War to regain it, and the Lesser Grail, a homunculus vessel, takes in
 * the souls of the fallen Servants. Illyasviel, wearing the Dress of Heaven, worked it to place Shirou's soul into a
 * puppet of Touko Aozaki's. The tainted Grail grants wishes only through All the World's Evils, in the worst way
 * (Kirei's wish granted as the Great Fire).
 *
 * <p>The three powers (the user's choice, 2026-12-08):
 * <ul>
 *   <li><b>The soul outlives the body.</b> When the Magician dies their soul stays and the body is made again where
 *       they fell, with everything they had. [gap-fill: unlimited; damage that bypasses invulnerability (the void,
 *       {@code /kill}) still kills, so a Magician cannot be stuck dying forever.]</li>
 *   <li><b>A soul into a new body</b> ({@link Soul}, the craft {@code soul_materialization}). A player who died within the last
 *       {@value #SOUL_WINDOW} ticks, within {@value #SOUL_RANGE} blocks of a prepared vessel, is drawn into it: they
 *       stand where it stood, healed, their lost levels back. Vessels: a placed Puppet Body (canon: Touko's puppet) or
 *       an Einzbern homunculus of the Magician's. [gap-fill: the target rules, the window, the range, players only;
 *       a Servant's incarnation is left out.]</li>
 *   <li><b>An inexhaustible store of magical energy</b> ({@link Dress}, the craft {@code dress_of_heaven}). While the Magician wears the
 *       Dress of Heaven their Od and Mana stand full every second. [gap-fill: a toggle, the Dress as an aura.]</li>
 * </ul>
 * Each is a use of the Magic ({@link MagicService#use}): the Counter Force answers the first, and Avalon blocks it
 * (a soul with Avalon sealed in its owner cannot be moved).
 *
 * <p><b>The twisted prize</b>: the winner of a tainted Grail holds the Third through All the World's Evils
 * ({@link Magicians.Magician#twisted}). [gap-fill, canon-flavoured: the mud's curse as Kiritsugu bore it; the black
 * Dress with red lines as Sakura's shadow.] The body comes back cursed and burning; the soul put in a vessel wakes
 * swallowed by the mud; the endless energy burns its bearer each second. An heir inherits the Magic clean.
 *
 * <p><b>The Einzbern way</b> [gap-fill, consistent with {@link com.fatemagecraft.magic.Paths}]: an Einzbern-grade
 * homunculus is a Lesser Grail; each Servant that leaves the world within {@value #LESSER_GRAIL_REACH} blocks of it
 * pours its soul in. With {@value #LESSER_GRAIL_SOULS} souls, standing within {@value #CIRCLE_RANGE} blocks of its
 * maker's consecrated ritual circle, its maker (Brand rank or above, holding no Magic) sneaking at it with an empty
 * hand and full Od and Mana works the rite: all of both spent, the vessel used up as the Grail manifests, the
 * Third theirs if no one holds it. The Counter Force answers at once, as on the other paths.
 */
public final class HeavensFeel {
    private HeavensFeel() {}

    public static final int SOUL_WINDOW = 6000;
    public static final double SOUL_RANGE = 64, VESSEL_RANGE = 8;
    public static final int LESSER_GRAIL_SOULS = 7;
    public static final double LESSER_GRAIL_REACH = 32;
    public static final int CIRCLE_RANGE = 6;
    /** What the twisted Dress burns each second. */
    public static final float TWISTED_BURN = 1f;
    public static final int GOLD = TrueMagic.THIRD.color, WHITE = 0xF8F4EC;
    private static final String SOUL = "fatemagecraft:departed_soul";

    /** Who wears the Dress of Heaven now. shortcut: lost on restart (the Dress comes off), fine for a toggle. */
    private static final Set<UUID> DRESSED = new HashSet<>();

    private static Optional<Magicians.Magician> third(ServerPlayer p) {
        return MagicService.magicians(p.level().getServer()).of(TrueMagic.THIRD).filter(m -> m.holder().equals(p.getUUID()));
    }

    public static boolean isMagician(ServerPlayer p) { return third(p).isPresent(); }

    public static boolean twisted(ServerPlayer p) { return third(p).map(Magicians.Magician::twisted).orElse(false); }

    public static boolean dressed(ServerPlayer p) { return DRESSED.contains(p.getUUID()); }

    private static void say(ServerPlayer p, String key, ChatFormatting style, Object... args) {
        p.sendSystemMessage(Component.translatable("message.fatemagecraft." + key, args).withStyle(style));
    }

    /** The cursed side of a twisted working: All the World's Evils, and fire. */
    private static void curse(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(ModEffects.ALL_THE_WORLDS_EVILS, BlackMudBlock.CURSE_TICKS));
        p.igniteForSeconds(BlackMudBlock.BURN_SECONDS);
        MagicFx.curse(p.level(), p.position().add(0, 1, 0), 30, 0.5, 0.05);
    }

    // ---- the prize --------------------------------------------------------------------------------------

    /**
     * The Grail manifested for {@code winner}: a player winner who holds no Magic is granted the Third, twisted if the
     * Grail is tainted. An NPC Master or a winner already a Magician gets nothing more [gap-fill].
     */
    public static boolean prize(ServerLevel level, UUID winner, boolean tainted) {
        if (winner == null) return false;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(winner);
        if (p == null || !MagicService.grant(p, TrueMagic.THIRD, tainted)) return false;
        if (tainted) {
            say(p, "third_twisted", ChatFormatting.DARK_RED);
            curse(p);
        } else say(p, "third_granted", ChatFormatting.GOLD);
        aura(p.level(), p, tainted, 3);
        return true;
    }

    // ---- the Dress of Heaven: the inexhaustible store --------------------------------------------------

    /** Puts the Dress of Heaven on, or takes it off. Public for tests. */
    public static boolean dress(ServerPlayer p) {
        if (!isMagician(p)) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.third_not_yours").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (DRESSED.remove(p.getUUID())) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.dress_of_heaven_off").withStyle(ChatFormatting.GRAY));
            return true;
        }
        if (!MagicService.use(p, TrueMagic.THIRD, null)) return false;
        DRESSED.add(p.getUUID());
        boolean t = twisted(p);
        MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 3f, t ? BlackMudBlock.EVIL_RED : GOLD);
        p.level().playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.4f);
        p.sendOverlayMessage(Component.translatable(t ? "message.fatemagecraft.dress_of_heaven_twisted" : "message.fatemagecraft.dress_of_heaven_on")
                .withStyle(t ? ChatFormatting.DARK_RED : ChatFormatting.GOLD));
        pulse(p);
        return true;
    }

    /** One second in the Dress: Od and Mana stand full; twisted, it burns. Public for tests. */
    public static void pulse(ServerPlayer p) {
        if (!dressed(p)) return;
        if (!isMagician(p)) { DRESSED.remove(p.getUUID()); return; }
        MagusData d = ModAttachments.get(p);
        d.setOd(d.odMax());
        d.setMana(d.manaCapacity());
        MagusSync.sendNow(p);
        boolean t = twisted(p);
        aura(p.level(), p, t, 1);
        if (t) {
            p.hurtServer(p.level(), BlackMudBlock.source(p.level()), TWISTED_BURN);
            p.igniteForSeconds(2);
            if (!p.hasEffect(ModEffects.ALL_THE_WORLDS_EVILS)) curse(p);
        }
    }

    /**
     * The Dress of Heaven as light: a white gown of falling motes and a crown of glyphs (Illya's white and gold); the
     * twisted Dress black with red lines (Sakura's shadow). Public for the tour.
     */
    public static void aura(ServerLevel level, net.minecraft.world.entity.LivingEntity who, boolean twisted, int strength) {
        Vec3 at = who.position();
        int gown = twisted ? BlackMudBlock.MUD : WHITE, trim = twisted ? BlackMudBlock.EVIL_RED : GOLD;
        for (int i = 0; i < 12 * strength; i++) {   // the gown: a flared cone of motes from the waist to the ground
            double a = level.getRandom().nextDouble() * Math.PI * 2, h = level.getRandom().nextDouble();
            double r = 0.3 + (1 - h) * 0.55;
            MagicFx.motes(level, at.add(Math.cos(a) * r, h * 1.1, Math.sin(a) * r), 1, 0.02, 0.0, i % 4 == 0 ? trim : gown);
        }
        MagicFx.glyphs(level, at.add(0, who.getBbHeight() + 0.25, 0), 4 * strength, 0.3, trim);   // the crown
        MagicFx.sparks(level, at.add(0, 1, 0), 3 * strength, 0.4, 0.6, 0.4, trim);
    }

    // ---- the soul outlives the body ----------------------------------------------------------------------

    /** The Magician died: the soul stays and the body is made again with all it had. Public for tests. */
    public static boolean outlive(ServerPlayer p, DamageSource source) {
        if (!isMagician(p) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        p.setHealth(p.getMaxHealth());
        p.removeAllEffects();
        p.clearFire();
        p.resetFallDistance();
        p.getFoodData().setFoodLevel(20);
        if (!MagicService.use(p, TrueMagic.THIRD, null)) return false;
        ServerLevel level = p.level();
        boolean t = twisted(p);
        MagicFx.stream(level, MagicFx.mote(t ? BlackMudBlock.EVIL_RED : GOLD), p.position().add(0, 6, 0), p.position().add(0, 1, 0), 3);
        MagicFx.motes(level, p.position().add(0, 1, 0), 80, 0.6, 0.08, t ? BlackMudBlock.MUD : WHITE);
        MagicFx.shockwave(level, p.position().add(0, 0.1, 0), 3f, t ? BlackMudBlock.EVIL_RED : GOLD);
        level.playSound(null, p, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 0.6f);
        if (t) {
            curse(p);
            say(p, "third_outlive_twisted", ChatFormatting.DARK_RED);
        } else say(p, "third_outlive", ChatFormatting.GOLD);
        return true;
    }

    // ---- a soul into a new body ----------------------------------------------------------------------------

    /** A player died: their soul lingers a while where they fell. Public for tests. */
    public static void departed(ServerPlayer respawned, ServerPlayer dead) {
        CompoundTag t = new CompoundTag();
        t.putLong("time", dead.level().getGameTime());
        t.putString("dim", dead.level().dimension().identifier().toString());
        t.putDouble("x", dead.getX());
        t.putDouble("y", dead.getY());
        t.putDouble("z", dead.getZ());
        t.putInt("levels", dead.experienceLevel);
        respawned.getPersistentData().put(SOUL, t);
    }

    /** A vessel near {@code p}: a Puppet Body block, or an Einzbern homunculus of theirs. */
    static Optional<Object> vessel(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos c = p.blockPosition();
        int r = (int) VESSEL_RANGE;
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r)))
            if (level.getBlockState(pos).is(ModBlocks.PUPPET_BODY.get()) && (best == null || pos.distSqr(c) < best.distSqr(c))) best = pos.immutable();
        if (best != null) return Optional.of(best);
        return level.getEntitiesOfClass(Homunculus.class, p.getBoundingBox().inflate(VESSEL_RANGE), h -> h.einzbern() && h.isOwnedBy(p))
                .stream().findFirst().map(h -> h);
    }

    /** The Magician places a departed soul into the vessel nearest them. Public for tests. */
    public static boolean materialize(ServerPlayer p) {
        if (!isMagician(p)) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.third_not_yours").withStyle(ChatFormatting.GRAY));
            return false;
        }
        ServerLevel level = p.level();
        Optional<Object> vessel = vessel(p);
        if (vessel.isEmpty()) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.third_no_vessel").withStyle(ChatFormatting.GRAY)); return false; }
        Vec3 at = vessel.get() instanceof BlockPos b ? Vec3.atBottomCenterOf(b) : ((Homunculus) vessel.get()).position();
        // the most recently departed soul that left its body near the vessel
        ServerPlayer soul = null;
        long newest = Long.MIN_VALUE;
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) {
            CompoundTag t = o.getPersistentData().getCompoundOrEmpty(SOUL);
            if (o == p || t.isEmpty()) continue;
            long time = t.getLongOr("time", 0);
            Vec3 fell = new Vec3(t.getDoubleOr("x", 0), t.getDoubleOr("y", 0), t.getDoubleOr("z", 0));
            if (level.getGameTime() - time > SOUL_WINDOW || !level.dimension().identifier().toString().equals(t.getStringOr("dim", ""))
                    || fell.distanceToSqr(at) > SOUL_RANGE * SOUL_RANGE || time <= newest) continue;
            newest = time;
            soul = o;
        }
        if (soul == null) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.third_no_soul").withStyle(ChatFormatting.GRAY)); return false; }
        if (!MagicService.use(p, TrueMagic.THIRD, soul)) return false;   // Avalon sealed in its owner turns the Magic away

        int levels = soul.getPersistentData().getCompoundOrEmpty(SOUL).getIntOr("levels", 0);
        soul.getPersistentData().remove(SOUL);
        if (vessel.get() instanceof BlockPos b) level.removeBlock(b, false);
        else ((Homunculus) vessel.get()).discard();
        boolean t = twisted(p);
        vesselVfx(level, p.position().add(0, 1.2, 0), at, t);
        soul.teleport(new TeleportTransition(level, at, Vec3.ZERO, soul.getYRot(), 0, TeleportTransition.DO_NOTHING));
        soul.setHealth(soul.getMaxHealth());
        soul.getFoodData().setFoodLevel(20);
        if (soul.experienceLevel < levels) soul.setExperienceLevels(levels);
        level.playSound(null, BlockPos.containing(at), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.3f);
        if (t) {
            BlackMudBlock.swallow(level, soul);   // the vessel corrupted: the soul wakes in the mud
            say(soul, "third_vessel_twisted", ChatFormatting.DARK_RED, p.getDisplayName());
        } else say(soul, "third_vessel", ChatFormatting.GOLD, p.getDisplayName());
        say(p, "third_vessel_done", ChatFormatting.GOLD, soul.getDisplayName());
        return true;
    }

    /** The soul streaming from the Magician into the vessel at {@code at}. Public for the tour. */
    public static void vesselVfx(ServerLevel level, Vec3 from, Vec3 at, boolean twisted) {
        MagicFx.stream(level, MagicFx.mote(twisted ? BlackMudBlock.EVIL_RED : GOLD), from, at.add(0, 1, 0), 3);
        MagicFx.motes(level, at.add(0, 1, 0), 60, 0.5, 0.05, twisted ? BlackMudBlock.MUD : WHITE);
        MagicFx.glyphs(level, at.add(0, 1, 0), 20, 0.6, twisted ? BlackMudBlock.EVIL_RED : GOLD);
    }

    // ---- the Einzbern way: a homunculus Lesser Grail -------------------------------------------------------

    /** A Servant left the world: an Einzbern homunculus near enough takes its soul in. Called from the Grail War. */
    public static void servantGone(ServantEntity e) {
        if (!(e.level() instanceof ServerLevel level)) return;
        level.getEntitiesOfClass(Homunculus.class, e.getBoundingBox().inflate(LESSER_GRAIL_REACH), Homunculus::einzbern).stream()
                .min(java.util.Comparator.comparingDouble(h -> h.distanceToSqr(e))).ifPresent(h -> {
                    h.setSouls(h.souls() + 1);
                    MagicFx.stream(level, MagicFx.mote(GOLD), e.position().add(0, 1, 0), h.position().add(0, 1, 0), 3);
                    if (h.getOwner() instanceof ServerPlayer o)
                        o.sendSystemMessage(Component.translatable("message.fatemagecraft.lesser_grail_soul", h.souls(), LESSER_GRAIL_SOULS)
                                .withStyle(st -> st.withColor(GOLD)));
                });
    }

    /** The maker's consecrated ritual circle within reach of the homunculus, if any. */
    static Optional<BlockPos> circle(ServerPlayer p, Homunculus h) {
        BlockPos c = h.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-CIRCLE_RANGE, -2, -CIRCLE_RANGE), c.offset(CIRCLE_RANGE, 2, CIRCLE_RANGE)))
            if (p.level().getBlockEntity(pos) instanceof BoundedFieldBlockEntity be && be.anchor().ritual && be.consecrated() && be.isOwner(p))
                return Optional.of(pos.immutable());
        return Optional.empty();
    }

    /** The Einzbern rite with the Lesser Grail {@code h}. Public for tests. */
    public static boolean einzbernRite(ServerPlayer p, Homunculus h) {
        if (!h.einzbern() || !h.isOwnedBy(p)) return false;
        if (h.souls() < LESSER_GRAIL_SOULS) return fail(p, "einzbern_souls", h.souls(), LESSER_GRAIL_SOULS);
        Optional<BlockPos> circle = circle(p, h);
        if (circle.isEmpty()) return fail(p, "einzbern_circle");
        if (Admission.state(p).magusRank().ordinal() < MagusRank.BRAND.ordinal()) return fail(p, "root_rank");
        if (MagicService.magicOf(p).isPresent()) return fail(p, "root_already");
        if (MagicService.magicians(p.level().getServer()).of(TrueMagic.THIRD).isPresent()) return fail(p, "path_held", TrueMagic.THIRD.title());
        MagusData d = ModAttachments.get(p);
        if (d.od() < d.odMax() || d.mana() < d.manaCapacity()) return fail(p, "einzbern_prana");
        d.setOd(0);
        d.setMana(0);
        MagusSync.sendNow(p);
        ServerLevel level = p.level();
        Vec3 c = Vec3.atCenterOf(circle.get());
        aura(level, h, false, 6);   // the Lesser Grail in the Dress of Heaven, once, as it becomes the Grail
        com.fatemagecraft.grail.HolyGrailWar.manifestVfx(level, h.position());
        MagicFx.stream(level, MagicFx.mote(GOLD), h.position().add(0, 1, 0), c, 3);
        h.discard();
        say(p, "einzbern_rite", ChatFormatting.GOLD);
        MagicService.grant(p, TrueMagic.THIRD);
        MagicService.use(p, TrueMagic.THIRD, null);   // opening the path is using the Magic
        return true;
    }

    private static boolean fail(ServerPlayer p, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft." + key, args).withStyle(ChatFormatting.GRAY));
        return false;
    }

    // ---- the workings ---------------------------------------------------------------------------------------

    public static final class Dress extends SignatureCraft {
        public Dress() { super(null, null, 0f, 0f, Target.SELF); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) { dress(c); }
    }

    public static final class Soul extends SignatureCraft {
        public Soul() { super(null, null, 20f, 20f, Target.SELF); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) { materialize(c); }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        /** Before the Crest, Avalon or a Puppet Body: the Magician's soul outlives the body, so nothing else is spent. */
        @SubscribeEvent
        public static void onDeath(LivingDeathEvent event) {
            if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer p && outlive(p, event.getSource())) event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onClone(PlayerEvent.Clone event) {
            if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer now && event.getOriginal() instanceof ServerPlayer dead) departed(now, dead);
        }

        @SubscribeEvent
        public static void onTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) pulse(p);
        }

        @SubscribeEvent
        public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { DRESSED.remove(event.getEntity().getUUID()); }
    }
}
