package com.fatemagecraft.grail;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.vfx.MagicFx;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The Holy Grail War as a world event (Grail War step 13), kept on the overworld. TYPE-MOON wiki, "Holy Grail
 * War", "Fuyuki Holy Grail War", "Lesser Grail", "Overseer": the Grail chooses seven Masters and marks them
 * with Command Spells; each summons one of the seven classes; the Church's Overseer supervises, keeps the
 * reclaimed Command Spells and shelters Masters who lose their Servants; each fallen Servant's soul goes into
 * the Lesser Grail; when the others have fallen the Grail manifests for the last pair. The War recurs about
 * every sixty years (the Fifth came after ten).
 * <p>Gap-fills: the War's centre (the nearest Ryuudou Temple, else the nearest Church, else where it was called) and {@value #RADIUS}-block
 * radius; the cycle as a game rule in days, off by default; awakened magi in the region chosen first, each
 * holding the class their own affinity would draw, the rest of the seats filled with {@link NpcMaster}s;
 * Assassin only through Caster (Sasaki Kojirou); a chosen Master who summons a class already seated summons
 * outside the War; NPC pairs seeking rivals every {@value #SEEK_SECONDS} seconds; sanctuary as the Church
 * calling off the War's hunters; the end at one seat standing (or none).
 * <p>Hooks for later steps: {@link #onGrailManifests} (step 15, the wish / the Third Magic; a clean Grail only).
 * Step 14: {@link #tainted}, the {@link #TAINTED} game rule; a tainted Grail pours its black mud instead
 * ({@link BlackMudBlock#pour}).
 */
public final class HolyGrailWar {
    private HolyGrailWar() {}

    public static final int RADIUS = 160;
    public static final int SEEK_SECONDS = 30;
    /** How far an NPC Master walks towards its rival each time it seeks, and how near the rival must be to fight. */
    public static final double STRIDE = 16, ENGAGE = 24;
    /** How far a Church is looked for around where the War is called. */
    public static final int CHURCH_SEARCH = 512;
    public static final int GOLD = 0xF2D675;
    public static final ResourceKey<Structure> CHURCH = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "church"));

    public enum Phase { IDLE, UNDERWAY, ENDED }

    /**
     * One of the seven seats.
     *
     * @param cls     the class (for a chosen Master not yet summoned, the class held for them)
     * @param master  the Master, player or {@link NpcMaster}; empty while Assassin waits for Caster's Kojirou
     * @param pending a chosen player who has yet to summon
     */
    public record Seat(ServantClass cls, Optional<UUID> master, boolean player, boolean pending, boolean fallen) {
        static final Codec<Seat> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(ServantClass::valueOf, ServantClass::name).fieldOf("class").forGetter(Seat::cls),
                UUIDUtil.CODEC.optionalFieldOf("master").forGetter(Seat::master),
                Codec.BOOL.optionalFieldOf("player", false).forGetter(Seat::player),
                Codec.BOOL.optionalFieldOf("pending", false).forGetter(Seat::pending),
                Codec.BOOL.optionalFieldOf("fallen", false).forGetter(Seat::fallen)
        ).apply(i, Seat::new));

        public boolean standing() { return master.isPresent() && !fallen; }

        boolean of(UUID m) { return master.map(m::equals).orElse(false); }

        Seat fall() { return new Seat(cls, master, player, pending, true); }
    }

    /**
     * The War's state.
     *
     * @param fallen  Servants taken into the Lesser Grail this War
     * @param nextWar game time of the next War by the cycle (0: not yet set)
     * @param winner  the last War's victor, if any
     */
    public record State(Phase phase, List<Seat> seats, BlockPos centre, int radius, int fallen, long nextWar, Optional<UUID> winner) {
        public static final State NONE = new State(Phase.IDLE, List.of(), BlockPos.ZERO, RADIUS, 0, 0, Optional.empty());

        public static final MapCodec<State> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.xmap(Phase::valueOf, Phase::name).optionalFieldOf("phase", Phase.IDLE).forGetter(State::phase),
                Seat.CODEC.listOf().optionalFieldOf("seats", List.of()).forGetter(State::seats),
                BlockPos.CODEC.optionalFieldOf("centre", BlockPos.ZERO).forGetter(State::centre),
                Codec.INT.optionalFieldOf("radius", RADIUS).forGetter(State::radius),
                Codec.INT.optionalFieldOf("fallen", 0).forGetter(State::fallen),
                Codec.LONG.optionalFieldOf("next_war", 0L).forGetter(State::nextWar),
                UUIDUtil.CODEC.optionalFieldOf("winner").forGetter(State::winner)
        ).apply(i, State::new));

        public boolean underway() { return phase == Phase.UNDERWAY; }

        public long standing() { return seats.stream().filter(Seat::standing).count(); }

        State withSeats(List<Seat> s) { return new State(phase, List.copyOf(s), centre, radius, fallen, nextWar, winner); }

        boolean inRegion(Vec3 p) { return p.distanceToSqr(Vec3.atBottomCenterOf(centre)) <= (double) radius * radius; }
    }

    // ---- the cycle, as a game rule ------------------------------------------------------------------

    private static final DeferredRegister<GameRule<?>> RULES = DeferredRegister.create(Registries.GAME_RULE, FateMagecraft.MOD_ID);
    /** Days between Wars; 0 (the default) means no War comes by itself. */
    public static final DeferredHolder<GameRule<?>, GameRule<Integer>> CYCLE_DAYS = RULES.register("grail_war_cycle_days",
            () -> new GameRule<>(GameRuleCategory.MISC, GameRuleType.INT, IntegerArgumentType.integer(0), GameRuleTypeVisitor::visitInteger,
                    Codec.intRange(0, Integer.MAX_VALUE), i -> i, 0, FeatureFlagSet.of()));

    /**
     * Whether this world's Grail is tainted (Grail War step 14), a world setting by the user's choice. On by default:
     * in canon the Fuyuki Grail is tainted from the Third War on, Angra Mainyu having fallen into it [gap-fill: the
     * default]. How a Grail comes to be tainted in play is left undecided for now (the user will come back to it).
     */
    public static final DeferredHolder<GameRule<?>, GameRule<Boolean>> TAINTED = RULES.register("grail_tainted",
            () -> new GameRule<>(GameRuleCategory.MISC, GameRuleType.BOOL, com.mojang.brigadier.arguments.BoolArgumentType.bool(),
                    GameRuleTypeVisitor::visitBoolean, Codec.BOOL, b -> b ? 1 : 0, true, FeatureFlagSet.of()));

    public static void register(IEventBus modBus) { RULES.register(modBus); }

    // ---- state --------------------------------------------------------------------------------------

    public static State state(ServerLevel any) { return any.getServer().overworld().getData(ModAttachments.GRAIL_WAR); }

    private static void set(ServerLevel any, State s) { any.getServer().overworld().setData(ModAttachments.GRAIL_WAR, s); }

    /** Times the Grail has manifested since the server started (for tests and status). */
    public static int manifestations;

    // ---- the start ----------------------------------------------------------------------------------

    public static final ResourceKey<Structure> RYUUDOU = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "ryuudou_temple"));
    public static final ResourceKey<Structure> EINZBERN = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "einzbern_castle"));

    /**
     * Where a War called near {@code near} is centred: the nearest Ryuudou Temple within reach (canon: "the Greater
     * Grail resides within an enormous cavern beneath the temple", the keystone of the leylines; step 16), else the
     * nearest Church, else {@code near}.
     */
    public static BlockPos centreFor(ServerLevel level, BlockPos near) {
        return centreFor(near, key -> nearest(level, key, near));
    }

    /**
     * The rule of {@link #centreFor(ServerLevel, BlockPos)} over any search: {@code nearest} gives the nearest
     * structure of a kind, or null. Public for tests (the test world generates no structures to search).
     */
    public static BlockPos centreFor(BlockPos near, java.util.function.Function<ResourceKey<Structure>, BlockPos> nearest) {
        BlockPos temple = nearest.apply(RYUUDOU);
        if (temple != null) return temple;
        BlockPos church = nearest.apply(CHURCH);
        return church == null ? near : church;
    }

    /** The nearest {@code key} structure within {@value #CHURCH_SEARCH} blocks of {@code near}, or null. */
    static BlockPos nearest(ServerLevel level, ResourceKey<Structure> key, BlockPos near) {
        var s = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(key);
        if (s.isEmpty()) return null;
        var hit = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(s.get()), near, CHURCH_SEARCH / 16, false);
        return hit == null ? null : hit.getFirst();
    }

    /** The place a canon Master lives in, or null: Illya's Einzbern Castle, Kuzuki's Ryuudou Temple. */
    public static ResourceKey<Structure> homeOf(MasterProfile profile) {
        return profile == MasterProfile.ILLYA ? EINZBERN : profile == MasterProfile.KUZUKI ? RYUUDOU : null;
    }

    /**
     * Where a canon Master lives, if their place stands near the War (step 16): Illya in Einzbern Castle, Kuzuki at
     * Ryuudou Temple (canon: he "was living amongst the monks", and Caster made it her Workshop). Null otherwise.
     */
    public static BlockPos home(ServerLevel level, MasterProfile profile, BlockPos centre) {
        ResourceKey<Structure> key = homeOf(profile);
        BlockPos at = key == null ? null : nearest(level, key, centre);
        if (at == null) return null;
        // on the place's Workshop Core (the castle's workshop, the temple's main hall) if its start can be read
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(key);
        var start = structure == null ? null : level.getChunk(at.getX() >> 4, at.getZ() >> 4).getStartForStructure(structure);
        if (start != null && start.isValid() && start.getPieces().getFirst() instanceof com.fatemagecraft.field.places.PlacePiece pp) return pp.core().above();
        return new BlockPos(at.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), at.getZ());
    }

    /**
     * A War begins: the Grail chooses its Masters. Awakened magi in the region come first (one bound already takes
     * the seat of its Servant's class; one unbound is marked with Command Spells and holds the class its affinity
     * would draw until it summons); every other class gets an {@link NpcMaster}, canon rarely; Assassin is Caster's
     * Kojirou. False if a War is already underway.
     */
    public static boolean start(ServerLevel any, BlockPos centre, int radius) {
        ServerLevel level = any.getServer().overworld();
        State old = state(level);
        if (old.underway()) return false;
        var r = level.getRandom();
        List<Seat> seats = new ArrayList<>();
        EnumSet<ServantClass> open = EnumSet.allOf(ServantClass.class);
        open.removeIf(cls -> !cls.seated());
        Vec3 c = Vec3.atBottomCenterOf(centre);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.position().distanceToSqr(c) > (double) radius * radius || !ModAttachments.get(p).isAwakened()) continue;
            var bond = Servants.bond(p);
            ServantClass cls = bond.kind().map(k -> k.servantClass).orElseGet(() -> Summoning.affinity(p).servantClass);
            // Avenger sits in Berserker's place, as Angra Mainyu did in the Third War (wiki "Angra Mainyu (Avenger)")
            if (!open.remove(cls == ServantClass.AVENGER ? ServantClass.BERSERKER : cls)) continue;   // that class is seated: the Grail chooses someone else
            seats.add(new Seat(cls, Optional.of(p.getUUID()), true, !bond.bound(), false));
            CommandSpells.grant(p);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.grail_war_chosen").withStyle(ChatFormatting.DARK_RED));
        }
        int n = 0;
        UUID npcCaster = null;
        for (ServantClass cls : ServantClass.values()) {
            if (cls == ServantClass.ASSASSIN || !open.contains(cls)) continue;
            ServantKind kind = kindOf(cls);
            MasterProfile profile = MasterProfile.MAGUS;
            if (r.nextFloat() < NpcMasters.CANON_CHANCE) {
                var canon = java.util.Arrays.stream(MasterProfile.values()).filter(p -> p.canon() && p.servant == kind).toList();
                if (!canon.isEmpty()) profile = canon.get(r.nextInt(canon.size()));
            }
            double a = Math.PI * 2 * n++ / 6;   // around the region, well inside it
            int x = (int) Math.floor(c.x + Math.cos(a) * radius * 0.6), z = (int) Math.floor(c.z + Math.sin(a) * radius * 0.6);
            BlockPos home = home(level, profile, centre);
            NpcMaster m = NpcMasters.spawn(level, home != null ? home : new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z), profile, kind);
            if (m == null) continue;
            open.remove(cls);
            seats.add(new Seat(cls, Optional.of(m.getUUID()), false, false, false));
            if (cls == ServantClass.CASTER) npcCaster = m.getUUID();
        }
        // Assassin: Sasaki Kojirou, whom only Caster summons; an NPC Caster brought him, a player Caster may yet
        seats.add(new Seat(ServantClass.ASSASSIN, Optional.ofNullable(npcCaster), false, false, false));
        set(level, new State(Phase.UNDERWAY, seats, centre, radius, 0, old.nextWar(), Optional.empty()));
        MagicFx.shockwave(level, c.add(0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.getX(), centre.getZ()) - c.y + 0.2, 0), 8f, CommandSpells.SEAL);
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.fatemagecraft.grail_war_begins",
                centre.getX(), centre.getZ()).withStyle(ChatFormatting.DARK_RED), false);
        return true;
    }

    static ServantKind kindOf(ServantClass cls) {
        for (ServantKind k : ServantKind.values()) if (k.servantClass == cls) return k;
        throw new IllegalArgumentException(cls.name());
    }

    /** A chosen Master summoned {@code kind}: the seat is theirs, or, if that class is seated, they summon outside the War. */
    static void summoned(ServerPlayer p, ServantKind kind) {
        State s = state(p.level());
        if (!s.underway()) return;
        List<Seat> seats = new ArrayList<>(s.seats());
        if (kind == ServantKind.SASAKI_KOJIROU) {   // a player Caster calls Assassin to the War's last seat
            boolean caster = seats.stream().anyMatch(t -> t.of(p.getUUID()) && t.cls() == ServantClass.CASTER && !t.fallen());
            for (int i = 0; i < seats.size(); i++)
                if (caster && seats.get(i).cls() == ServantClass.ASSASSIN && seats.get(i).master().isEmpty() && !seats.get(i).fallen())
                    seats.set(i, new Seat(ServantClass.ASSASSIN, Optional.of(p.getUUID()), true, false, false));
            set(p.level(), s.withSeats(seats));
            return;
        }
        for (int i = 0; i < seats.size(); i++) {
            Seat t = seats.get(i);
            if (!t.pending() || !t.of(p.getUUID())) continue;
            boolean taken = seats.stream().anyMatch(o -> o != t && o.cls() == kind.servantClass && o.master().isPresent());
            if (taken) seats.remove(i);   // shortcut: the seat lapses rather than passing to another; a later War may refill it
            else seats.set(i, new Seat(kind.servantClass, t.master(), true, false, false));
            break;
        }
        set(p.level(), s.withSeats(seats));
    }

    // ---- during -------------------------------------------------------------------------------------

    /** A Servant left the world, slain or returned to the Throne: its soul goes into the Lesser Grail if it held a seat. */
    static void servantGone(ServantEntity e) {
        com.fatemagecraft.magic.third.HeavensFeel.servantGone(e);   // an Einzbern homunculus near enough takes the soul in (step 15)
        if (!(e.level() instanceof ServerLevel level) || e.master().isEmpty()) return;
        State s = state(level);
        if (!s.underway()) return;
        List<Seat> seats = new ArrayList<>(s.seats());
        UUID m = e.master().get();
        for (int i = 0; i < seats.size(); i++) {
            Seat t = seats.get(i);
            if (t.fallen() || t.pending() || !t.of(m) || t.cls() != e.kind().servantClass) continue;
            seats.set(i, t.fall());
            State next = new State(s.phase(), List.copyOf(seats), s.centre(), s.radius(), s.fallen() + 1, s.nextWar(), s.winner());
            set(level, next);
            // the soul streams off towards the Lesser Grail
            Vec3 from = e.position().add(0, 1, 0);
            Vec3 to = Vec3.atCenterOf(s.centre()).subtract(from).multiply(1, 0, 1);
            to = from.add(to.lengthSqr() < 1e-4 ? Vec3.ZERO : to.normalize().scale(Math.min(24, to.length()))).add(0, 10, 0);
            MagicFx.stream(level, MagicFx.mote(GOLD), from, to, 3);
            MagicFx.motes(level, from, 40, 0.5, 0.1, GOLD);
            level.playSound(null, e, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5f, 0.5f);
            level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.fatemagecraft.grail_war_fallen",
                    Component.translatable(t.cls().key()), next.fallen()).withStyle(st -> st.withColor(GOLD)), false);
            if (next.standing() <= 1) end(level);
            return;
        }
    }

    /** NPC pairs seek rivals: within reach their Servant is set on the nearest rival; otherwise the Master walks towards it. */
    static void seek(ServerLevel level, State s) {
        for (Seat t : s.seats()) {
            if (!t.standing() || t.player() || !(level.getEntity(t.master().get()) instanceof NpcMaster m)) continue;
            ServantEntity mine = servantOf(level, t);
            if (mine == null || mine.held() || (mine.getTarget() != null && mine.getTarget().isAlive())) continue;
            LivingEntity rival = null;
            double best = Double.MAX_VALUE;
            for (Seat o : s.seats()) {
                if (o == t || !o.standing() || o.pending() || o.of(t.master().get())) continue;
                LivingEntity body = servantOf(level, o);
                if (body == null && o.player()) body = level.getServer().getPlayerList().getPlayer(o.master().get());
                if (body == null || body.level() != level || !s.inRegion(body.position())) continue;
                double d = body.distanceToSqr(m);
                if (d < best) { best = d; rival = body; }
            }
            if (rival == null) continue;
            if (best <= ENGAGE * ENGAGE) mine.setTarget(rival);
            else {
                Vec3 step = m.position().add(rival.position().subtract(m.position()).normalize().scale(STRIDE));
                m.getNavigation().moveTo(step.x, step.y, step.z, 1.0);
            }
        }
    }

    /** The seat's Servant, if it stands in this level. */
    static ServantEntity servantOf(ServerLevel level, Seat t) {
        if (t.master().isEmpty()) return null;
        UUID m = t.master().get();
        return level.getEntities(ModEntities.SERVANT.get(), e -> e.isAlive() && e.kind().servantClass == t.cls() && e.master().map(m::equals).orElse(false))
                .stream().findFirst().orElse(null);
    }

    /** A Master who lost their Servant and reached the Church: the Overseer shelters them, and the War's hunters turn away. */
    static void sanctuary(ServerLevel level, State s) {
        for (Seat t : s.seats()) {
            if (!t.fallen() || !t.player()) continue;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(t.master().get());
            if (p == null || p.level() != level || !level.structureManager().getStructureWithPieceAt(p.blockPosition(), h -> h.is(CHURCH)).isValid()) continue;
            for (var hunter : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(48),
                    e -> (e instanceof NpcMaster || e instanceof ServantEntity) && e.getTarget() == p))
                hunter.setTarget(null);
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.grail_war_sanctuary").withStyle(ChatFormatting.GOLD));
        }
    }

    // ---- the end ------------------------------------------------------------------------------------

    /**
     * One seat (or none) stands: the Grail manifests at the centre for the last pair, the Command Spells the Grail
     * took back pass to the Overseer, and the War is over.
     */
    public static void end(ServerLevel any) {
        ServerLevel level = any.getServer().overworld();
        State s = state(level);
        if (!s.underway()) return;
        Optional<UUID> winner = s.seats().stream().filter(Seat::standing).map(t -> t.master().get()).findFirst();
        int x = s.centre().getX(), z = s.centre().getZ();
        Vec3 at = new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 0.2, z + 0.5);
        manifestVfx(level, at);
        manifestations++;
        if (tainted(level)) {
            // The tainted Grail: its contents, the black mud, pour out and burn (the Great Fire of Fuyuki), and the
            // winner's wish is granted "in the worst way": the Third, twisted through All the World's Evils (step 15).
            BlackMudBlock.pour(level, BlockPos.containing(at));
            level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.fatemagecraft.grail_war_tainted")
                    .withStyle(st -> st.withColor(BlackMudBlock.EVIL_RED)), false);
            com.fatemagecraft.magic.third.HeavensFeel.prize(level, winner.orElse(null), true);
        } else onGrailManifests(level, winner.orElse(null));
        CommandSpells.toOverseer(level);
        int days = level.getGameRules().get(CYCLE_DAYS.get());
        set(level, new State(Phase.ENDED, List.of(), s.centre(), s.radius(), s.fallen(),
                days > 0 ? level.getGameTime() + days * 24000L : 0, winner));
        bar.removeAllPlayers();
        Component who = winner.map(u -> {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
            return p != null ? p.getName() : level.getEntity(u) instanceof NpcMaster m ? m.getName() : Component.translatable("message.fatemagecraft.grail_war_nobody");
        }).orElse(Component.translatable("message.fatemagecraft.grail_war_nobody"));
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.fatemagecraft.grail_war_ends", who).withStyle(st -> st.withColor(GOLD)), false);
    }

    /** The Grail manifests: a pillar of light over the centre. Public for the tour. */
    public static void manifestVfx(ServerLevel level, Vec3 at) {
        MagicFx.shockwave(level, at, 12f, GOLD);
        MagicFx.glyphs(level, at.add(0, 1, 0), 160, 3.0, GOLD);
        MagicFx.stream(level, MagicFx.mote(0xFFFFFF), at, at.add(0, 40, 0), 4);
        MagicFx.stream(level, MagicFx.mote(GOLD), at.add(0.6, 0, 0), at.add(0.6, 40, 0), 3);
        MagicFx.stream(level, MagicFx.mote(GOLD), at.add(-0.6, 0, 0), at.add(-0.6, 40, 0), 3);
        MagicFx.motes(level, at.add(0, 3, 0), 200, 2.5, 0.15, GOLD);
        MagicFx.shockwave(level, at.add(0, 0.2, 0), 24f, 0xFFFFFF);
        for (int k = 0; k < 8; k++) {   // a colonnade of light round the pillar: the Cup of Heaven opening
            double a = k * Math.PI / 4;
            Vec3 foot = at.add(Math.cos(a) * 3.5, 0, Math.sin(a) * 3.5);
            MagicFx.stream(level, MagicFx.mote(k % 2 == 0 ? 0xFFFFFF : GOLD), foot, foot.add(0, 30, 0), 5);
        }
        MagicFx.stream(level, MagicFx.mote(0xFFFFFF), at.add(0, 0, 0.4), at.add(0, 48, 0.4), 6);   // the pillar's white core
        MagicFx.motes(level, at.add(0, 40, 0), 300, 6.0, 0.2, GOLD);   // the crown where the pillar spills over
        level.playSound(null, BlockPos.containing(at), SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 4f, 0.5f);
        level.playSound(null, BlockPos.containing(at), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 2f, 1.2f);
    }

    /**
     * A clean Grail has manifested for {@code winner} (a player or {@link NpcMaster}, or null if no pair survived): a
     * player winner is granted the Third Magic, Heaven's Feel (step 15, {@link com.fatemagecraft.magic.third.HeavensFeel#prize}).
     */
    public static void onGrailManifests(ServerLevel level, UUID winner) {
        com.fatemagecraft.magic.third.HeavensFeel.prize(level, winner, false);
    }

    /** Whether this world's Grail is tainted (Angra Mainyu, the black mud): the {@link #TAINTED} game rule. */
    public static boolean tainted(ServerLevel level) { return level.getServer().overworld().getGameRules().get(TAINTED.get()); }

    /** An operator calls the War off: no Grail, the Grail's seals to the Overseer. */
    public static void stop(ServerLevel any) {
        ServerLevel level = any.getServer().overworld();
        State s = state(level);
        if (!s.underway()) return;
        CommandSpells.toOverseer(level);
        set(level, new State(Phase.ENDED, List.of(), s.centre(), s.radius(), s.fallen(), s.nextWar(), Optional.empty()));
        bar.removeAllPlayers();
    }

    // ---- ticking: the status bar, rivals, sanctuary, the cycle ---------------------------------------

    private static final ServerBossEvent bar = new ServerBossEvent(UUID.fromString("6f3e2a8e-1c5b-4f0a-9d0e-7a2b5c4d3e21"),
            Component.translatable("message.fatemagecraft.grail_war_bar", 7, 7), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);

    static void second(ServerLevel level) {
        State s = state(level);
        long t = level.getGameTime();
        if (!s.underway()) {
            int days = level.getGameRules().get(CYCLE_DAYS.get());
            if (days <= 0 || t % 1200 != 0) return;
            if (s.nextWar() == 0) set(level, new State(s.phase(), s.seats(), s.centre(), s.radius(), s.fallen(), t + days * 24000L, s.winner()));
            else if (t >= s.nextWar()) start(level, centreFor(level, level.getRespawnData().pos()), RADIUS);
            return;
        }
        long seats = Math.max(1, s.seats().stream().filter(x -> x.master().isPresent()).count());
        bar.setName(Component.translatable("message.fatemagecraft.grail_war_bar", s.standing(), seats));
        bar.setProgress(Math.clamp(s.standing() / (float) seats, 0f, 1f));
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            boolean in = p.level() == level && s.inRegion(p.position());
            if (in) bar.addPlayer(p); else bar.removePlayer(p);
        }
        if (t % (SEEK_SECONDS * 20L) < 20) seek(level, s);
        if (t % 100 < 20) sanctuary(level, s);
        if (s.standing() <= 1 && s.fallen() > 0) end(level);
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            ServerLevel o = event.getServer().overworld();
            if (o.getGameTime() % 20 == 0) second(o);
        }

        @SubscribeEvent
        public static void onStopped(ServerStoppedEvent event) { bar.removeAllPlayers(); }

        @SubscribeEvent
        public static void onCommands(RegisterCommandsEvent event) {
            event.getDispatcher().register(Commands.literal("grailwar").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(Commands.literal("start").executes(ctx -> {
                        ServerLevel o = ctx.getSource().getServer().overworld();
                        BlockPos near = ctx.getSource().getLevel() == o ? BlockPos.containing(ctx.getSource().getPosition()) : o.getRespawnData().pos();
                        if (!start(o, centreFor(o, near), RADIUS)) { ctx.getSource().sendFailure(Component.translatable("message.fatemagecraft.grail_war_already")); return 0; }
                        return 1;
                    }))
                    .then(Commands.literal("end").executes(ctx -> { stop(ctx.getSource().getServer().overworld()); return 1; }))
                    .then(Commands.literal("status").executes(ctx -> {
                        State s = state(ctx.getSource().getServer().overworld());
                        ctx.getSource().sendSuccess(() -> Component.literal("Holy Grail War: " + s.phase() + ", centre " + s.centre().toShortString()
                                + ", radius " + s.radius() + ", Lesser Grail " + s.fallen() + " fallen, next by cycle " + s.nextWar()), false);
                        for (Seat t : s.seats())
                            ctx.getSource().sendSuccess(() -> Component.translatable(t.cls().key()).append(": "
                                    + t.master().map(UUID::toString).orElse("-") + (t.player() ? " (player)" : " (NPC)")
                                    + (t.pending() ? " pending" : "") + (t.fallen() ? " fallen" : "")), false);
                        return s.seats().size();
                    })));
        }
    }
}
