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
 */
public class WorkshopBlockEntity extends BlockEntity {
    public static final int RADIUS = 16;
    public static final int HEIGHT = 10;
    /** Ley strength at the core above which the Workshop counts as built on a Spiritual Ground. */
    public static final float SPIRITUAL_GROUND = 0.15f;

    private @Nullable UUID owner;
    private String ownerName = "";
    /** Guests the owner invited in; the Workshop does not turn against them. */
    private final Set<UUID> invited = new HashSet<>();

    public WorkshopBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WORKSHOP.get(), pos, state);
    }

    public @Nullable UUID owner() { return owner; }
    public String ownerName() { return ownerName; }

    public void claim(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getName().getString();
        setChanged();
    }

    public void abandon() {
        owner = null;
        ownerName = "";
        invited.clear();
        setChanged();
    }

    public boolean invited(UUID who) { return invited.contains(who); }

    public void setInvited(UUID who, boolean in) {
        if (in ? invited.add(who) : invited.remove(who)) setChanged();
    }

    public boolean contains(BlockPos p) {
        BlockPos c = getBlockPos();
        return Math.abs(p.getX() - c.getX()) <= RADIUS && Math.abs(p.getZ() - c.getZ()) <= RADIUS
                && Math.abs(p.getY() - c.getY()) <= HEIGHT;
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

    public boolean onSpiritualGround() {
        return leyline() >= SPIRITUAL_GROUND;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WorkshopBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % 40 != 0 || be.owner == null) return;
        if (!be.isActive()) { be.abandon(); return; }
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
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putString("owner_name", ownerName);
        output.store("invited", UUIDUtil.CODEC.listOf(), java.util.List.copyOf(invited));
    }
}
