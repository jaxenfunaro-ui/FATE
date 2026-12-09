package com.fatemagecraft.field;

import com.fatemagecraft.magus.energy.ManaDensity;
import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A Bounded Field (結界) on one of its canon anchors ({@link FieldAnchor}: runestone, Jewel Barrier,
 * ritual circle). It stores prana, fed by the ambient Mana where it stands (so a field on a leyline
 * sustains itself) and by its owner, and pays {@link BoundedFieldMode#upkeep} every second while raised.
 * Capacity, reach, income and upkeep come from the anchor.
 *
 * <ul>
 *   <li>Inside its owner's Workshop it reaches {@value FieldAnchor#WORKSHOP_BONUS} blocks further and
 *       draws twice the Mana.</li>
 *   <li>A ritual circle stays inert until its owner stands in it with circuits open for
 *       {@value FieldAnchor#RITUAL_SECONDS} seconds.</li>
 *   <li>An intruder is a hostile mob or a player other than the owner (spectators excepted).</li>
 * </ul>
 */
public class BoundedFieldBlockEntity extends BlockEntity {
    /** Prana per second per unit of ambient Mana density (0.35 in a plain Overworld field: 0.175/s). */
    public static final float INCOME = 0.5f;
    public static final float REPEL_COST = 1f;
    private static final int ALARM_COOLDOWN = 100;

    private @Nullable UUID owner;
    private String ownerName = "";
    private float prana;
    private boolean starved;
    private boolean consecrated;
    private int ritualSeconds;
    /** Game time of the last alarm; far enough back that the first intruder rings at once (Long.MIN_VALUE overflowed). */
    private long lastAlarm = -ALARM_COOLDOWN;
    private final Set<UUID> inside = new HashSet<>();

    public BoundedFieldBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BOUNDED_FIELD.get(), pos, state);
    }

    // ---- state ---------------------------------------------------------------------------

    public @Nullable UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public float prana() { return prana; }
    public boolean isOwner(Player p) { return owner != null && owner.equals(p.getUUID()); }

    public FieldAnchor anchor() {
        return getBlockState().getBlock() instanceof BoundedFieldBlock b ? b.anchor : FieldAnchor.RUNESTONE;
    }

    public float capacity() { return anchor().capacity; }

    /** A ritual circle's ritual is done (other anchors need none). */
    public boolean consecrated() { return consecrated || !anchor().ritual; }

    public BoundedFieldMode mode() {
        return getBlockState().getValue(BoundedFieldBlock.MODE);
    }

    /** Raised, owned and paid for. */
    public boolean isPowered() {
        return owner != null && mode() != BoundedFieldMode.OFF && !starved && consecrated();
    }

    public void claim(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getName().getString();
        setChanged();
    }

    /** Adds prana, returns how much was accepted. */
    public float addPrana(float amount) {
        float accepted = Math.max(0, Math.min(amount, capacity() - prana));
        prana += accepted;
        if (accepted > 0) { starved = false; setChanged(); }
        return accepted;
    }

    public void setPrana(float v) { prana = Math.max(0, Math.min(capacity(), v)); setChanged(); }

    public @Nullable WorkshopBlockEntity workshop() {
        if (level == null) return null;
        WorkshopBlockEntity w = FieldRegistry.workshopOf(level, owner, getBlockPos());
        return w != null && w.isActive() ? w : null;
    }

    public int radius() {
        return anchor().radius + (workshop() != null ? FieldAnchor.WORKSHOP_BONUS : 0);
    }

    public Vec3 center() {
        return Vec3.atCenterOf(getBlockPos());
    }

    public boolean contains(Vec3 p) {
        int r = radius();
        return p.distanceToSqr(center()) <= (double) r * r;
    }

    public boolean isIntruder(LivingEntity e) {
        if (!e.isAlive() || e.isSpectator()) return false;
        if (e instanceof Player p) return !isOwner(p);
        return e instanceof Enemy;
    }

    // ---- tick ----------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, BoundedFieldBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        // Spread fields over the second so many stones don't all tick together.
        if ((level.getGameTime() + (pos.asLong() & 15)) % 20 != 0) return;
        be.second(sl);
    }

    /** One second of the field's life. Public for tests. */
    public void second(ServerLevel sl) {
        if (owner == null) return;
        FieldAnchor anchor = anchor();
        WorkshopBlockEntity ws = workshop();
        float income = ManaDensity.sample(sl, getBlockPos()) * INCOME * anchor.income * (ws != null ? 2f : 1f);
        prana = Math.min(anchor.capacity, prana + income);
        setChanged();
        if (!consecrated()) { ritual(sl); return; }

        BoundedFieldMode mode = mode();
        float upkeep = mode.upkeep * anchor.upkeep;
        if (mode == BoundedFieldMode.OFF) { inside.clear(); return; }
        if (prana < upkeep) {
            if (!starved) notifyOwner(sl, Component.translatable("message.fatemagecraft.field_starved", where())
                    .withStyle(ChatFormatting.GRAY), false);
            starved = true;
            inside.clear();
            return;
        }
        starved = false;
        prana -= upkeep;

        int r = radius();
        Vec3 c = center();
        List<LivingEntity> near = sl.getEntitiesOfClass(LivingEntity.class, new AABB(getBlockPos()).inflate(r + 24),
                e -> e.isAlive());
        switch (mode) {
            case ALARM -> alarm(sl, c, r, near);
            case REPEL -> repel(sl, c, r, near);
            case CONCEAL -> conceal(c, r, near);
            case TIME_ACCEL -> com.fatemagecraft.emiya.TimeField.accel(sl, this, r, near);
            case TIME_STAGNATE -> com.fatemagecraft.emiya.TimeField.stagnate(sl, this, r, near);
            case ISOLATE -> Isolation.wall(sl, c, r);
            default -> {}
        }
        if (sl.getGameTime() % 60 < 20) shimmer(sl, c, r, mode.color);
    }

    /**
     * A second of the circle's ritual: its owner stands in it with circuits open. Stepping out or
     * closing the circuits starts it over.
     */
    private void ritual(ServerLevel sl) {
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(owner);
        Vec3 c = center();
        boolean tending = p != null && p.level() == sl && p.position().distanceToSqr(c.x, p.getY(), c.z) <= 2.25
                && Math.abs(p.getY() - getBlockPos().getY()) < 2
                && com.fatemagecraft.registry.ModAttachments.get(p).circuitsActive();
        if (!tending) { ritualSeconds = 0; return; }
        ritualSeconds++;
        MagicFx.motes(sl, c, 6 + ritualSeconds * 2, 0.8, 0.02, RITUAL_COLOR);
        // Waver's Bounded Field cigar halves the work
        int needed = p.hasEffect(com.fatemagecraft.registry.ModEffects.FIELD_BLEND) ? Math.max(1, anchor().ritualSeconds() / 2) : anchor().ritualSeconds();
        if (ritualSeconds < needed) {
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.field_ritual", ritualSeconds, needed)
                    .withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return;
        }
        consecrated = true;
        setChanged();
        sl.playSound(null, getBlockPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.8f);
        MagicFx.shockwave(sl, c.add(0, -0.4, 0), radius(), RITUAL_COLOR);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.field_consecrated").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** The sealing circle's red glow. */
    private static final int RITUAL_COLOR = 0xE04050;

    private void alarm(ServerLevel sl, Vec3 c, int r, List<LivingEntity> near) {
        Set<UUID> now = new HashSet<>();
        LivingEntity first = null;
        for (LivingEntity e : near) {
            if (!isIntruder(e) || e.position().distanceToSqr(c) > (double) r * r) continue;
            now.add(e.getUUID());
            if (!inside.contains(e.getUUID())) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false, true));
                if (first == null) first = e;
            }
        }
        inside.clear();
        inside.addAll(now);
        if (first != null && sl.getGameTime() - lastAlarm >= ALARM_COOLDOWN) {
            lastAlarm = sl.getGameTime();
            ServerPlayer o = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
            // the bell still rings here; only the report to an owner across a historical Workshop's walls is lost
            if (o == null || !WorkshopService.cutOff(sl, getBlockPos(), o.level(), o.blockPosition(), owner)) notifyOwner(sl, Component.translatable("message.fatemagecraft.field_alarm", first.getDisplayName(), where())
                    .withStyle(ChatFormatting.GOLD), true);
            MagicFx.shockwave(sl, c.add(0, -0.4, 0), r, BoundedFieldMode.ALARM.color);
        }
    }

    private void repel(ServerLevel sl, Vec3 c, int r, List<LivingEntity> near) {
        for (LivingEntity e : near) {
            if (!isIntruder(e) || e.position().distanceToSqr(c) > (double) r * r) continue;
            if (e instanceof Player p) {
                if (p.isCreative()) continue;
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 40, 0, false, false, true));
                continue;
            }
            if (prana < REPEL_COST) break;
            prana -= REPEL_COST;
            Vec3 d = e.position().subtract(c);
            Vec3 h = new Vec3(d.x, 0, d.z);
            h = h.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : h.normalize();
            e.push(h.x * 0.9, 0.35, h.z * 0.9);
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false, true));
            MagicFx.sparks(sl, e.position().add(0, e.getBbHeight() * 0.5, 0), 6, 0.3, 0.4, 0.3, BoundedFieldMode.REPEL.color);
        }
    }

    private void conceal(Vec3 c, int r, List<LivingEntity> near) {
        double r2 = (double) r * r;
        for (LivingEntity e : near) {
            if (e instanceof Mob mob && mob.getTarget() != null
                    && mob.position().distanceToSqr(c) > r2 && mob.getTarget().position().distanceToSqr(c) <= r2) {
                mob.setTarget(null);
            }
        }
    }

    /** A thin ring of motes along the boundary at the stone's height. */
    private static void shimmer(ServerLevel sl, Vec3 c, int r, int color) {
        int n = 8 + r;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            MagicFx.motes(sl, c.add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 1, 0.1, 0.01, color);
        }
    }

    private Component where() {
        BlockPos p = getBlockPos();
        return Component.literal(p.getX() + ", " + p.getY() + ", " + p.getZ());
    }

    private void notifyOwner(ServerLevel sl, Component msg, boolean bell) {
        ServerPlayer p = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
        if (p == null) return;
        p.sendSystemMessage(msg, true);
        if (bell) p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BELL_BLOCK),
                SoundSource.BLOCKS, p.getX(), p.getY(), p.getZ(), 0.8f, 1.3f, sl.getRandom().nextLong()));
    }

    // ---- lookup for events -----------------------------------------------------------------

    /**
     * True if a raised People-Clearing field hides {@code target} from {@code seeker}: the target
     * stands inside it and the seeker outside. Araya's mobile Rokudou Kyoukai hides its caster the same way.
     */
    public static boolean concealed(Level level, Vec3 target, Vec3 seeker) {
        if (com.fatemagecraft.magecraft.craft.RokudouKyoukai.hides(level, target, seeker)) return true;
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(level)) {
            if (f.isRemoved() || f.mode() != BoundedFieldMode.CONCEAL || !f.isPowered()) continue;
            if (f.contains(target) && !f.contains(seeker)) return true;
        }
        return false;
    }

    // ---- persistence ---------------------------------------------------------------------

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
        prana = input.getFloatOr("prana", 0f);
        starved = input.getBooleanOr("starved", false);
        consecrated = input.getBooleanOr("consecrated", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putString("owner_name", ownerName);
        output.putFloat("prana", prana);
        output.putBoolean("starved", starved);
        output.putBoolean("consecrated", consecrated);
    }
}
