package com.fatemagecraft.field;

import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a Workshop does for its owner while they stand in it:
 * <ul>
 *   <li>Ambient Mana +{@value #DENSITY_BONUS} (+{@value #SPIRITUAL_BONUS} more on a Spiritual Ground).</li>
 *   <li>Od regenerates ×{@value #OD_REGEN}.</li>
 *   <li>Magecraft costs ×{@value #COST}.</li>
 * </ul>
 * And against anyone else: Lord El-Melloi II Case Files vol.1, "the moment they operated within
 * another magus's Workshop, the Mysteries and magecraft they could employ would be severely
 * limited; the very land and air would be against them." A magus standing in another's active
 * Workshop, neither its owner nor invited, casts at ×{@value #INTRUDER_COST} prana and
 * ×{@value #INTRUDER_MYSTERY} Mystery.
 * Gap-fills: both numbers; that only players count as intruders (the mod's NPC magi do not cast
 * through {@link com.fatemagecraft.magus.energy.PranaService} or the chant); that one's own
 * Workshop wins where two overlap; and invitations for ordinary magi (canon names them only for a
 * Dead Apostle's lair, "accessible only by those who are invited in"), given with
 * {@code /magus workshop invite <player>}.
 * Each age tier ({@link WorkshopBlockEntity#tier()}) adds a little to all of these, both ways
 * (gap-fill: canon only says a Workshop is built over "years, decades, generations").
 * Within a historical Workshop ({@link WorkshopBlockEntity#isHistorical()}) magical communication
 * cannot cross its walls: Lord El-Melloi II Case Files vol.2, "any magical means of communication
 * would naturally be cut off within a historical Workshop". See {@link #cutOff}.
 * Earth or Heavens ({@link WorkshopBlockEntity.Kind}): a Workshop deep underground regenerates Od a
 * further ×+{@value #EARTH_OD_REGEN} and weighs harder on intruders (×+{@value #EARTH_INTRUDER_COST}
 * prana, ×−{@value #EARTH_INTRUDER_MYSTERY} Mystery: the land itself is theirs); one at a great height
 * draws +{@value #HEAVENS_DENSITY} ambient Mana and makes its owner's Astromancy ×{@value #HEAVENS_ASTROMANCY}
 * ({@link com.fatemagecraft.astromancy.Astromancy#strength}). Gap-fill: canon names only the two
 * powers, not what each gives; these bonuses and numbers are ours.
 * Fortified. Fate/Zero, Kayneth's Workshop: "protected by twenty-four layers of bounded barriers,
 * a countless amount of summoned monsters, various traps". Each of the owner's powered Bounded
 * Fields inside is a layer: intruders pay ×+{@value #LAYER_COST} prana and lose {@value #LAYER_MYSTERY}
 * Mystery per layer, up to {@value #MAX_LAYERS} layers (Kayneth's count). The owner's familiars told to
 * stay inside, and their raised dead inside, turn on uninvited intruders ({@link #intruderNear}).
 * Gap-fill: the per-layer numbers, and that a layer is any powered field of the owner's.
 * A wilderness Workshop ({@link WorkshopBlockEntity#wilderness()}) gives all of its bonuses, both
 * ways, at ×{@value #WILD_FACTOR} strength (gap-fill: spread over a far larger area).
 * Whether a player is in their Workshop is re-checked every second (with the Mana sample) and
 * cached here, so the per-tick hooks stay cheap.
 */
public final class WorkshopService {
    private WorkshopService() {}

    public static final float DENSITY_BONUS = 0.25f;
    public static final float SPIRITUAL_BONUS = 0.15f;
    public static final float OD_REGEN = 1.5f;
    public static final float COST = 0.85f;
    public static final float INTRUDER_COST = 1.5f;
    public static final float INTRUDER_MYSTERY = 0.6f;
    /** Earth / Heavens bonuses (gap-fill). */
    public static final float EARTH_OD_REGEN = 0.5f, EARTH_INTRUDER_COST = 0.25f, EARTH_INTRUDER_MYSTERY = 0.1f,
            HEAVENS_DENSITY = 0.2f, HEAVENS_ASTROMANCY = 1.25f;
    /** Added per age tier (gap-fill). */
    /** Fortification layers and the wilderness thinning (gap-fills). */
    public static final float LAYER_COST = 0.05f, LAYER_MYSTERY = 0.01f, WILD_FACTOR = 0.5f;
    public static final int MAX_LAYERS = 24;
    public static final float TIER_DENSITY = 0.05f, TIER_OD_REGEN = 0.1f, TIER_COST = 0.03f,
            TIER_INTRUDER_COST = 0.1f, TIER_INTRUDER_MYSTERY = 0.05f;

    /**
     * A Workshop passing with its family's Magic Crest: stamped on the crest item when the crest
     * leaves its bearer, handed to whoever grafts it. Canon: a Workshop is the labour of
     * "generations", "designed to suit... a family's magecraft", and the Crest is what the family
     * passes down. Gap-fill: that the two pass together, and only while the bearer still owns it.
     */
    public record Heirloom(GlobalPos workshop, UUID bearer) {
        public static final com.mojang.serialization.Codec<Heirloom> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("workshop").forGetter(Heirloom::workshop),
                net.minecraft.core.UUIDUtil.CODEC.fieldOf("bearer").forGetter(Heirloom::bearer)
        ).apply(i, Heirloom::new));
        public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Heirloom> STREAM_CODEC =
                net.minecraft.network.codec.StreamCodec.composite(GlobalPos.STREAM_CODEC, Heirloom::workshop,
                        net.minecraft.core.UUIDUtil.STREAM_CODEC, Heirloom::bearer, Heirloom::new);

        public static @Nullable Heirloom of(ServerPlayer bearer) {
            return ModAttachments.get(bearer).workshop().map(w -> new Heirloom(w, bearer.getUUID())).orElse(null);
        }
    }

    /** {@code heir} grafted a crest carrying {@code h}: the Workshop, its age and guests, is theirs. */
    public static void inherit(ServerPlayer heir, Heirloom h) {
        ServerLevel level = heir.level().getServer().getLevel(h.workshop().dimension());
        if (level == null || !(level.getChunkAt(h.workshop().pos()).getBlockEntity(h.workshop().pos()) instanceof WorkshopBlockEntity w)
                || !h.bearer().equals(w.owner()) || heir.getUUID().equals(w.owner())) return;
        long age = w.age();
        claim(heir, w);
        w.setAge(age);
        heir.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_inherited").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /**
     * Theft. Lord El-Melloi II Case Files vol.1: "It is possible for a magus to steal other's
     * Workshop." Canon gives no procedure; all of this is gap-fill. With the owner away (offline, or
     * anywhere outside the Workshop's bounds: a Workshop is never taken from under its owner), an
     * intruder who has broken every one of the owner's Bounded Fields inside it sneak-uses the core
     * and works a seizure rite for {@value #SEIZE_SECONDS} s, staying within {@value #SEIZE_REACH}
     * blocks of it with circuits open and paying {@value #SEIZE_COST} prana a second (more, for the
     * Workshop's hostility). Stepping away, closing the circuits, running dry or the owner's return
     * breaks it. On success the Workshop is the thief's, its age kept and its guests turned out. The
     * owner, if online, is warned when the rite begins, unless a historical Workshop's walls cut the
     * warning off ({@link #cutOff}); an offline owner learns of the loss on their next refresh.
     */
    public static final int SEIZE_SECONDS = 60;
    public static final double SEIZE_REACH = 4;
    public static final float SEIZE_COST = 2f;

    private static final class Seizure {
        final WorkshopBlockEntity w;
        final UUID owner;
        int seconds;
        Seizure(WorkshopBlockEntity w, UUID owner) { this.w = w; this.owner = owner; }
    }

    /** Thief → their seizure rite in progress. */
    private static final Map<UUID, Seizure> SEIZING = new ConcurrentHashMap<>();

    /** Begins the seizure rite at another magus's core; false (with the reason told) if it cannot begin. */
    public static boolean beginSeizure(ServerPlayer thief, WorkshopBlockEntity w) {
        UUID owner = w.owner();
        if (owner == null || owner.equals(thief.getUUID())) return false;
        MagusData data = ModAttachments.get(thief);
        int fields = ownerFields(w, false);
        Component why = !data.isAwakened() ? Component.translatable("message.fatemagecraft.not_awakened")
                : !data.circuitsActive() ? Component.translatable("message.fatemagecraft.workshop_seize_circuits")
                : !ownerAway(w) ? Component.translatable("message.fatemagecraft.workshop_seize_owner")
                : fields > 0 ? Component.translatable("message.fatemagecraft.workshop_seize_fields", fields) : null;
        if (why != null) {
            thief.sendSystemMessage(why.copy().withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        SEIZING.put(thief.getUUID(), new Seizure(w, owner));
        ServerLevel level = (ServerLevel) w.getLevel();
        MagicFx.shockwave(level, net.minecraft.world.phys.Vec3.atCenterOf(w.getBlockPos()), 3f, SEIZE_COLOR);
        thief.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_seize_begin").withStyle(ChatFormatting.DARK_RED), true);
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p != null && !cutOff(level, w.getBlockPos(), p.level(), p.blockPosition(), null))
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_seize_warning", thief.getDisplayName()).withStyle(ChatFormatting.RED));
        return true;
    }

    private static final int SEIZE_COLOR = 0xB03A3A;

    /** One second of the rite (from the circuit tick): pays, checks it holds, and seizes at the end. */
    public static void tickSeizure(ServerPlayer thief) {
        Seizure s = SEIZING.get(thief.getUUID());
        if (s == null) return;
        WorkshopBlockEntity w = s.w;
        net.minecraft.world.phys.Vec3 core = net.minecraft.world.phys.Vec3.atCenterOf(w.getBlockPos());
        if (w.isRemoved() || !s.owner.equals(w.owner()) || thief.level() != w.getLevel()
                || thief.position().distanceTo(core) > SEIZE_REACH || !ownerAway(w)
                || !com.fatemagecraft.magus.energy.PranaService.channel(thief, ModAttachments.get(thief), SEIZE_COST, null).success()) {
            SEIZING.remove(thief.getUUID());
            thief.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_seize_broken").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        MagicFx.glyphs((ServerLevel) w.getLevel(), core.add(0, 0.9, 0), 4 + s.seconds / 10, 0.5 + s.seconds / 40.0, SEIZE_COLOR);
        if (++s.seconds < SEIZE_SECONDS) {
            thief.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_seize_progress", s.seconds * 100 / SEIZE_SECONDS)
                    .withStyle(ChatFormatting.DARK_RED), true);
            return;
        }
        SEIZING.remove(thief.getUUID());
        UUID was = w.owner();
        long age = w.age();
        w.abandon();   // the old owner's guests are turned out
        claim(thief, w);
        w.setAge(age);
        thief.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_seized").withStyle(ChatFormatting.LIGHT_PURPLE));
        ServerPlayer p = thief.level().getServer().getPlayerList().getPlayer(was);
        if (p != null) refresh(p);
    }

    /** Away: offline, or anywhere outside the Workshop's bounds. */
    private static boolean ownerAway(WorkshopBlockEntity w) {
        ServerPlayer p = w.owner() == null ? null : ((ServerLevel) w.getLevel()).getServer().getPlayerList().getPlayer(w.owner());
        return p == null || p.level() != w.getLevel() || !w.contains(p.blockPosition());
    }

    /** The owner's Bounded Fields standing inside the Workshop (only powered ones, if {@code powered}). */
    private static int ownerFields(WorkshopBlockEntity be, boolean powered) {
        int fields = 0;
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(be.getLevel()))
            if (!f.isRemoved() && be.owner() != null && be.owner().equals(f.owner()) && be.contains(f.getBlockPos())
                    && (!powered || f.isPowered())) fields++;
        return fields;
    }

    /** Fortification layers against intruders: the owner's powered fields inside, capped. */
    public static int layers(WorkshopBlockEntity be) {
        return Math.min(MAX_LAYERS, ownerFields(be, true));
    }

    /**
     * The nearest player within {@code range} of {@code at} intruding, uninvited, in {@code owner}'s
     * Workshop that holds {@code where}: whom the owner's guards and raised dead attack there.
     */
    public static @Nullable Player intruderNear(ServerLevel level, @Nullable UUID owner, net.minecraft.core.BlockPos where,
                                                net.minecraft.world.phys.Vec3 at, double range) {
        WorkshopBlockEntity w = FieldRegistry.workshopOf(level, owner, where);
        if (w == null || !w.isActive()) return null;
        Player best = null;
        for (Player p : level.players())
            if (p.isAlive() && !p.isSpectator() && intruding(p) == w && p.distanceToSqr(at) < range * range
                    && (best == null || p.distanceToSqr(at) < best.distanceToSqr(at))) best = p;
        return best;
    }

    /** True if {@code p} intrudes in {@code owner}'s Workshop that holds {@code where}. */
    public static boolean intrudes(Player p, UUID owner, net.minecraft.core.BlockPos where) {
        WorkshopBlockEntity w = intruding(p);
        return w != null && owner.equals(w.owner()) && w.contains(where);
    }

    /** Sneak-use of one's own core: makes it a wilderness Workshop (on wild ground) or back. */
    public static void toggleWilderness(ServerPlayer player, WorkshopBlockEntity be) {
        boolean wild = !be.wilderness();
        if (wild && !be.wildGround()) {
            player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_not_wild").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        be.setWilderness(wild);
        MagicFx.shockwave((ServerLevel) be.getLevel(), net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos()), be.radius(), 0x6FA84A);
        player.sendSystemMessage(Component.translatable(wild ? "message.fatemagecraft.workshop_wild" : "message.fatemagecraft.workshop_tame", be.radius())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        refresh(player);
    }

    /** {@code m} thinned toward 1 in a wilderness Workshop. */
    private static float wild(WorkshopBlockEntity w, float m) {
        return w.wilderness() ? 1 + (m - 1) * WILD_FACTOR : m;
    }

    /** Player → the Workshop they currently stand in (their own, active). */
    private static final Map<UUID, WorkshopBlockEntity> INSIDE = new ConcurrentHashMap<>();
    /** Player → another magus's active Workshop they trespass in, uninvited. */
    private static final Map<UUID, WorkshopBlockEntity> INTRUDING = new ConcurrentHashMap<>();

    public static void claim(ServerPlayer player, WorkshopBlockEntity be) {
        MagusData data = ModAttachments.get(player);
        if (!data.isAwakened()) {
            player.sendSystemMessage(Component.translatable("message.fatemagecraft.not_awakened").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        ServerLevel level = (ServerLevel) be.getLevel();
        GlobalPos old = data.workshop().orElse(null);
        if (old != null && !(old.dimension() == level.dimension() && old.pos().equals(be.getBlockPos()))) {
            ServerLevel oldLevel = level.getServer().getLevel(old.dimension());
            if (oldLevel != null && oldLevel.isLoaded(old.pos()) && oldLevel.getBlockEntity(old.pos()) instanceof WorkshopBlockEntity w
                    && player.getUUID().equals(w.owner())) w.abandon();
            player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_moved").withStyle(ChatFormatting.GRAY));
        }
        be.claim(player);
        data.setWorkshop(GlobalPos.of(level.dimension(), be.getBlockPos()));
        level.playSound(null, be.getBlockPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.8f);
        MagicFx.shockwave(level, net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos()), be.radius(), be.onSpiritualGround() ? 0x3BE8A0 : 0xE7C15C);
        player.sendSystemMessage(Component.translatable(be.onSpiritualGround()
                ? "message.fatemagecraft.workshop_claimed_ley" : "message.fatemagecraft.workshop_claimed")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        if (be.kind() != WorkshopBlockEntity.Kind.NEITHER)
            player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_claimed_" + be.kind().name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        refresh(player);
    }

    public static void status(ServerPlayer player, WorkshopBlockEntity be) {
        if (be.owner() == null) {
            player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_unclaimed").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int fields = ownerFields(be, false);
        player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_status", be.ownerName(),
                Component.translatable(be.onSpiritualGround() ? "field.fatemagecraft.spiritual_ground" : "field.fatemagecraft.ordinary_ground"),
                Math.round(be.leyline() * 100), Component.translatable("field.fatemagecraft.workshop_age_" + be.tier()),
                be.age() / WorkshopBlockEntity.DAY, fields, layers(be),
                Component.translatable("field.fatemagecraft.workshop_kind_" + be.kind().name().toLowerCase(java.util.Locale.ROOT)),
                Component.translatable(be.wilderness() ? "field.fatemagecraft.workshop_wild" : "field.fatemagecraft.workshop_close", be.radius())).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** Re-checks whether {@code player} stands in their own Workshop; announces entering and leaving. */
    public static void refresh(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        WorkshopBlockEntity now = null;
        GlobalPos claimed = data.workshop().orElse(null);
        // stolen (or passed on) while they were away: forget it. shortcut: only noticed once its chunk is loaded
        ServerLevel cl = claimed == null ? null : player.level().getServer().getLevel(claimed.dimension());
        if (cl != null && cl.isLoaded(claimed.pos()) && cl.getBlockEntity(claimed.pos()) instanceof WorkshopBlockEntity lost
                && lost.owner() != null && !player.getUUID().equals(lost.owner())) {
            data.setWorkshop(null);
            claimed = null;
            player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_lost").withStyle(ChatFormatting.RED));
        }
        if (claimed != null && claimed.dimension() == player.level().dimension()) {
            WorkshopBlockEntity w = FieldRegistry.workshopOf(player.level(), player.getUUID(), player.blockPosition());
            if (w != null && w.getBlockPos().equals(claimed.pos())) now = w;
        }
        WorkshopBlockEntity before = now == null ? INSIDE.remove(player.getUUID()) : INSIDE.put(player.getUUID(), now);
        if ((before == null) != (now == null)) {
            player.sendSystemMessage(Component.translatable(now != null ? "message.fatemagecraft.workshop_enter" : "message.fatemagecraft.workshop_leave")
                    .withStyle(ChatFormatting.DARK_PURPLE), true);
        }
        WorkshopBlockEntity foreign = null;
        if (now == null) for (WorkshopBlockEntity w : FieldRegistry.workshops(player.level()))
            if (!w.isRemoved() && w.owner() != null && !player.getUUID().equals(w.owner()) && w.contains(player.blockPosition())
                    && !w.invited(player.getUUID()) && w.isActive()) { foreign = w; break; }
        WorkshopBlockEntity was = foreign == null ? INTRUDING.remove(player.getUUID()) : INTRUDING.put(player.getUUID(), foreign);
        if ((was == null) != (foreign == null)) {
            player.sendSystemMessage(Component.translatable(foreign != null ? "message.fatemagecraft.workshop_intrude" : "message.fatemagecraft.workshop_intrude_leave")
                    .withStyle(ChatFormatting.DARK_RED), true);
        }
    }

    /** The owner invites {@code guest} into (or, with {@code invite} false, out of) their Workshop. */
    public static boolean invite(ServerPlayer owner, ServerPlayer guest, boolean invite) {
        GlobalPos claimed = ModAttachments.get(owner).workshop().orElse(null);
        ServerLevel level = claimed == null ? null : owner.level().getServer().getLevel(claimed.dimension());
        if (level == null || !level.isLoaded(claimed.pos()) || !(level.getBlockEntity(claimed.pos()) instanceof WorkshopBlockEntity w)
                || !owner.getUUID().equals(w.owner()) || owner == guest) {
            owner.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_none").withStyle(ChatFormatting.GRAY));
            return false;
        }
        w.setInvited(guest.getUUID(), invite);
        owner.sendSystemMessage(Component.translatable(invite ? "message.fatemagecraft.workshop_invited" : "message.fatemagecraft.workshop_uninvited",
                guest.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        refresh(guest);
        return true;
    }

    public static @Nullable WorkshopBlockEntity intruding(Player player) {
        WorkshopBlockEntity w = INTRUDING.get(player.getUUID());
        return w == null || w.isRemoved() ? null : w;
    }

    /** Read where a chant's Mystery is made ({@code AriaChant#castNow}). */
    public static float mysteryFactor(Player player) {
        WorkshopBlockEntity w = intruding(player);
        return w != null ? wild(w, INTRUDER_MYSTERY - TIER_INTRUDER_MYSTERY * w.tier() - (earth(w) ? EARTH_INTRUDER_MYSTERY : 0f)
                - LAYER_MYSTERY * layers(w)) : 1f;
    }

    public static @Nullable WorkshopBlockEntity inside(Player player) {
        WorkshopBlockEntity w = INSIDE.get(player.getUUID());
        return w == null || w.isRemoved() ? null : w;
    }

    public static float densityBonus(Player player) {
        WorkshopBlockEntity w = inside(player);
        return w == null ? 0f : wild(w, 1 + DENSITY_BONUS + TIER_DENSITY * w.tier() + (w.onSpiritualGround() ? SPIRITUAL_BONUS : 0f)
                + (w.kind() == WorkshopBlockEntity.Kind.HEAVENS ? HEAVENS_DENSITY : 0f)) - 1;
    }

    public static float odRegenMultiplier(Player player) {
        WorkshopBlockEntity w = inside(player);
        return w != null ? wild(w, OD_REGEN + TIER_OD_REGEN * w.tier() + (earth(w) ? EARTH_OD_REGEN : 0f)) : 1f;
    }

    public static float costMultiplier(Player player) {
        WorkshopBlockEntity w = inside(player), x = w == null ? intruding(player) : null;
        return w != null ? wild(w, COST - TIER_COST * w.tier())
                : x != null ? wild(x, INTRUDER_COST + TIER_INTRUDER_COST * x.tier() + (earth(x) ? EARTH_INTRUDER_COST : 0f) + LAYER_COST * layers(x)) : 1f;
    }

    private static boolean earth(WorkshopBlockEntity w) { return w.kind() == WorkshopBlockEntity.Kind.EARTH; }

    /** Astromancy multiplier: ×{@value #HEAVENS_ASTROMANCY} in one's own Workshop of the Heavens. */
    public static float astromancyFactor(Player player) {
        WorkshopBlockEntity w = inside(player);
        return w != null && w.kind() == WorkshopBlockEntity.Kind.HEAVENS ? HEAVENS_ASTROMANCY : 1f;
    }

    /**
     * True when a magical message from {@code a} to {@code b} would cross the walls of a historical
     * Workshop: one end inside it and the other outside (or in another world). Used by familiar
     * senses, Bounded Field alarms and the Goblin Nest; public so the Grail War's Master–Servant
     * link can call it too. Gap-fills: which means count (the mod's magical messages, not chat);
     * that the Workshop's owner and invited guests are not cut off; and that only a Workshop still
     * claimed ({@link WorkshopBlockEntity#isActive()}) cuts anything off.
     */
    public static boolean cutOff(net.minecraft.world.level.Level la, net.minecraft.core.BlockPos a,
                                 net.minecraft.world.level.Level lb, net.minecraft.core.BlockPos b, @Nullable UUID sender) {
        return walls(la, a, lb, b, sender) || la != lb && walls(lb, b, la, a, sender);
    }

    public static boolean cutOff(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos a, net.minecraft.core.BlockPos b, @Nullable UUID sender) {
        return cutOff(level, a, level, b, sender);
    }

    private static boolean walls(net.minecraft.world.level.Level l, net.minecraft.core.BlockPos p,
                                 net.minecraft.world.level.Level other, net.minecraft.core.BlockPos q, @Nullable UUID sender) {
        for (WorkshopBlockEntity w : FieldRegistry.workshops(l))
            if (!w.isRemoved() && w.contains(p) != (l == other && w.contains(q)) && w.isHistorical() && w.isActive()
                    && (sender == null || !sender.equals(w.owner()) && !w.invited(sender))) return true;
        return false;
    }

    /** The sender learns the Workshop's walls cut their message off. */
    public static void tellCutOff(ServerPlayer sender) {
        sender.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_cut_off").withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    public static void forget(Player player) {
        SEIZING.remove(player.getUUID());
        INSIDE.remove(player.getUUID());
        INTRUDING.remove(player.getUUID());
    }

    public static void clear() {
        SEIZING.clear();
        INSIDE.clear();
        INTRUDING.clear();
    }
}
