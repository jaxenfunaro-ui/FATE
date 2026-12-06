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
    /** Added per age tier (gap-fill). */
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
        MagicFx.shockwave(level, net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos()), WorkshopBlockEntity.RADIUS, be.onSpiritualGround() ? 0x3BE8A0 : 0xE7C15C);
        player.sendSystemMessage(Component.translatable(be.onSpiritualGround()
                ? "message.fatemagecraft.workshop_claimed_ley" : "message.fatemagecraft.workshop_claimed")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        refresh(player);
    }

    public static void status(ServerPlayer player, WorkshopBlockEntity be) {
        if (be.owner() == null) {
            player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_unclaimed").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int fields = 0;
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(be.getLevel()))
            if (!f.isRemoved() && be.owner().equals(f.owner()) && be.contains(f.getBlockPos())) fields++;
        player.sendSystemMessage(Component.translatable("message.fatemagecraft.workshop_status", be.ownerName(),
                Component.translatable(be.onSpiritualGround() ? "field.fatemagecraft.spiritual_ground" : "field.fatemagecraft.ordinary_ground"),
                Math.round(be.leyline() * 100), Component.translatable("field.fatemagecraft.workshop_age_" + be.tier()),
                be.age() / WorkshopBlockEntity.DAY, fields).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** Re-checks whether {@code player} stands in their own Workshop; announces entering and leaving. */
    public static void refresh(ServerPlayer player) {
        MagusData data = ModAttachments.get(player);
        WorkshopBlockEntity now = null;
        GlobalPos claimed = data.workshop().orElse(null);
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
        return w != null ? INTRUDER_MYSTERY - TIER_INTRUDER_MYSTERY * w.tier() : 1f;
    }

    public static @Nullable WorkshopBlockEntity inside(Player player) {
        WorkshopBlockEntity w = INSIDE.get(player.getUUID());
        return w == null || w.isRemoved() ? null : w;
    }

    public static float densityBonus(Player player) {
        WorkshopBlockEntity w = inside(player);
        return w == null ? 0f : DENSITY_BONUS + TIER_DENSITY * w.tier() + (w.onSpiritualGround() ? SPIRITUAL_BONUS : 0f);
    }

    public static float odRegenMultiplier(Player player) {
        WorkshopBlockEntity w = inside(player);
        return w != null ? OD_REGEN + TIER_OD_REGEN * w.tier() : 1f;
    }

    public static float costMultiplier(Player player) {
        WorkshopBlockEntity w = inside(player), x = w == null ? intruding(player) : null;
        return w != null ? COST - TIER_COST * w.tier() : x != null ? INTRUDER_COST + TIER_INTRUDER_COST * x.tier() : 1f;
    }

    public static void forget(Player player) {
        INSIDE.remove(player.getUUID());
        INTRUDING.remove(player.getUUID());
    }

    public static void clear() {
        INSIDE.clear();
        INTRUDING.clear();
    }
}
