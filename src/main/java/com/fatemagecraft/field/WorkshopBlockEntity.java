package com.fatemagecraft.field;

import com.fatemagecraft.magus.energy.ManaDensity;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A magus's Workshop (工房). TYPE-MOON wiki: a Workshop is "a magus's base of operations... where
 * a magus is at their strongest", ideally raised on a Spiritual Ground (霊地).
 *
 * <p>The core claims a box {@value #RADIUS} blocks out and {@value #HEIGHT} up and down. Inside it,
 * its owner draws more Mana, regenerates Od faster and casts for less (see {@link WorkshopService});
 * the owner's Bounded Fields inside it reach further and feed better. Each magus keeps one Workshop:
 * claiming a new core abandons the old one.
 *
 * <p>Age. Lord El-Melloi II Case Files: a Workshop "is something a magus created after years,
 * decades, generations of labour. If a Magic Crest is an artificial organ, then a Magical Workshop
 * is like an artificial world." Its age counts from the claim (game time, so it grows while the
 * chunk is unloaded too) and passes to an heir with the Crest; abandoning it loses it. Gap-fills:
 * the tiers and their thresholds ({@link #TIER_DAYS}, in Minecraft days), and what a tier raises
 * (see {@link WorkshopService}).
 *
 * <p>Earth or Heavens. Lord El-Melloi II Case Files vol.2: "Many magi prefer to have their Magical
 * Workshops either underground or at the highest possible point. It is a difference on whether you
 * want to channel the power of the Earth or the power of the Heavens." See {@link Kind}.
 *
 * <p>Wilderness. TYPE-MOON wiki, Magical Workshop: "The technique of using a large area in the
 * wilderness as a Magical Workshop is an old tradition in Europe." Its owner sneak-uses the core to
 * make it a wilderness Workshop, {@value #WILD_RADIUS} blocks out and {@value #WILD_HEIGHT} up and
 * down, its bonuses thinner ({@link WorkshopService#WILD_FACTOR}); only on wild ground
 * ({@link #wildGround()}). Gap-fills: the toggle, the sizes, and the wild-ground rule.
 */
public class WorkshopBlockEntity extends BlockEntity {
    public static final int RADIUS = 16;
    public static final int HEIGHT = 10;
    /** Ley strength at the core above which the Workshop counts as built on a Spiritual Ground. */
    public static final float SPIRITUAL_GROUND = 0.15f;
    public static final long DAY = 24000;
    /** Days old at which a Workshop becomes new, established, old, historical (gap-fill). */
    public static final long[] TIER_DAYS = {0, 3, 10, 30};

    /**
     * Where the core draws from. Gap-fills: EARTH is {@value #EARTH_DEPTH}+ blocks under the surface
     * at its column (the topmost solid block), or anywhere in Albion (canon: "traditionally the power of
     * Earth was strong" in England, "even the Clock Tower holds a plethora of underground Magical
     * Workshops"); HEAVENS is at Y {@value #HEAVENS_Y} or higher with nothing solid above (the Iselma family
     * Workshop tops the Tower of the Moon); anything else is NEITHER.
     */
    public enum Kind { NEITHER, EARTH, HEAVENS }
    public static final int EARTH_DEPTH = 12, HEAVENS_Y = 150;
    /** A wilderness Workshop's reach, and how far out wild ground is sampled (gap-fills). */
    public static final int WILD_RADIUS = 48, WILD_HEIGHT = 24, WILD_SAMPLE = 24;
    private boolean wilderness;

    private @Nullable UUID owner;
    /** Recomputed on claim and every 2 s while owned; not saved. */
    private Kind kind = Kind.NEITHER;
    private String ownerName = "";
    /** Guests the owner invited in; the Workshop does not turn against them. */
    private final Set<UUID> invited = new HashSet<>();
    /** Game time the Workshop was claimed; its age counts from here. */
    private long claimedAt;
    /**
     * Age an unclaimed core already carries: a canon Workshop generated old (gap-fill, see
     * {@link com.fatemagecraft.field.places.PlacePiece}). Its first claimant keeps it.
     */
    private long heritage;
    /** Deaths of living things within its bounds, toward Hounouden Rokujyuyonshou ({@link Hounouden}). */
    private int deaths;

    public WorkshopBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WORKSHOP.get(), pos, state);
    }

    public @Nullable UUID owner() { return owner; }
    public String ownerName() { return ownerName; }

    public void claim(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getName().getString();
        claimedAt = level.getGameTime() - heritage;
        heritage = 0;
        classify();
        setChanged();
    }

    /** Generates the core already held by {@code owner}, who is no player (worldgen: Souren Araya's Ogawa Apartment). */
    public void bestow(UUID owner, String name) {
        this.owner = owner;
        ownerName = name;
        claimedAt = -heritage;
        heritage = 0;
        setChanged();
    }

    public void abandon() {
        owner = null;
        ownerName = "";
        invited.clear();
        claimedAt = 0;
        deaths = 0;
        setChanged();
    }

    public int deaths() { return deaths; }

    /** Sets the death count (one more from {@link Hounouden#death}; any count from tests). */
    public void setDeaths(int n) {
        deaths = n;
        setChanged();
    }

    /** The Workshop has become Hounouden Rokujyuyonshou, its owner's internal world. */
    public boolean hounouden() { return deaths >= Hounouden.DEATHS; }

    public boolean invited(UUID who) { return invited.contains(who); }

    /** Ticks since the claim; while unclaimed, the age it was generated with (0 for a crafted core). */
    public long age() { return owner == null ? heritage : level == null ? 0 : level.getGameTime() - claimedAt; }

    /** Generates the unclaimed core already {@code ticks} old (worldgen: needs no level). */
    public void setHeritage(long ticks) {
        heritage = ticks;
        setChanged();
    }

    /** Sets the age: kept through inheritance (and set by tests). */
    public void setAge(long ticks) {
        claimedAt = level.getGameTime() - ticks;
        setChanged();
    }

    /** 0 new, 1 established, 2 old, 3 historical. */
    public int tier() {
        int t = 0;
        while (t + 1 < TIER_DAYS.length && age() >= TIER_DAYS[t + 1] * DAY) t++;
        return t;
    }

    /** A historical Workshop (read by step 3: no magical communication reaches in or out). */
    public boolean isHistorical() { return tier() == TIER_DAYS.length - 1; }

    public void setInvited(UUID who, boolean in) {
        if (in ? invited.add(who) : invited.remove(who)) setChanged();
    }

    public boolean contains(BlockPos p) {
        BlockPos c = getBlockPos();
        return Math.abs(p.getX() - c.getX()) <= radius() && Math.abs(p.getZ() - c.getZ()) <= radius()
                && Math.abs(p.getY() - c.getY()) <= (wilderness ? WILD_HEIGHT : HEIGHT);
    }

    public int radius() { return wilderness ? WILD_RADIUS : RADIUS; }

    public boolean wilderness() { return wilderness; }

    public void setWilderness(boolean wild) {
        wilderness = wild;
        setChanged();
    }

    /**
     * Wild ground (gap-fill): the core stands under open sky outside Albion, and the surface at eight
     * points {@value #WILD_SAMPLE} blocks around it is all natural ground, water or trees.
     */
    public boolean wildGround() {
        BlockPos c = getBlockPos();
        if (level == null || level.dimension() == com.fatemagecraft.association.AlbionTomb.LEVEL || !level.canSeeSky(c.above())) return false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) continue;
            int x = c.getX() + dx * WILD_SAMPLE, z = c.getZ() + dz * WILD_SAMPLE;
            BlockState s = level.getBlockState(new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z));
            if (!(s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.tags.BlockTags.SAND) || s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                    || s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.SNOW) || s.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                    || !s.getFluidState().isEmpty())) return false;
        }
        return true;
    }

    /** False once its owner has claimed a different core (checked while the owner is online). */
    public boolean isActive() {
        if (owner == null || !(level instanceof ServerLevel sl)) return false;
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(owner);
        if (p == null) return true;
        GlobalPos claimed = ModAttachments.get(p).workshop().orElse(null);
        return claimed != null && claimed.dimension() == level.dimension() && claimed.pos().equals(getBlockPos());
    }

    /** Ley strength at the core (0..0.55). */
    public float leyline() {
        return level instanceof ServerLevel sl ? ManaDensity.leyline(sl.getSeed(), getBlockPos().getX(), getBlockPos().getZ()) : 0f;
    }

    public Kind kind() { return kind; }

    /** Re-reads where the core stands (on claim and on the slow tick, never per cast). */
    public void classify() {
        BlockPos p = getBlockPos();
        if (level == null) { kind = Kind.NEITHER; return; }
        // the heightmap, not sky light: it follows block changes at once
        int above = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - p.getY();
        kind = level.dimension() == com.fatemagecraft.association.AlbionTomb.LEVEL || above > EARTH_DEPTH ? Kind.EARTH
                : p.getY() >= HEAVENS_Y && above <= 1 ? Kind.HEAVENS : Kind.NEITHER;
    }

    public boolean onSpiritualGround() {
        return leyline() >= SPIRITUAL_GROUND;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WorkshopBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % 40 != 0 || be.owner == null) return;
        if (!be.isActive()) { be.abandon(); return; }
        be.classify();
        Vec3 top = Vec3.atCenterOf(pos).add(0, 0.9, 0);
        MagicFx.glyphs(sl, top, 2, 0.3, be.onSpiritualGround() ? 0x3BE8A0 : 0xE7C15C);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) FieldRegistry.add(this);
    }

    @Override
    public void setRemoved() {
        FieldRegistry.remove(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        FieldRegistry.remove(this);
        super.onChunkUnloaded();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        ownerName = input.getStringOr("owner_name", "");
        invited.clear();
        input.read("invited", UUIDUtil.CODEC.listOf()).ifPresent(invited::addAll);
        claimedAt = input.getLongOr("claimed_at", 0L);
        wilderness = input.getBooleanOr("wilderness", false);
        heritage = input.getLongOr("heritage", 0L);
        deaths = input.getIntOr("deaths", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putString("owner_name", ownerName);
        output.store("invited", UUIDUtil.CODEC.listOf(), java.util.List.copyOf(invited));
        output.putLong("claimed_at", claimedAt);
        output.putBoolean("wilderness", wilderness);
        output.putLong("heritage", heritage);
        output.putInt("deaths", deaths);
    }
}
