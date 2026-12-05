package com.fatemagecraft.association;

import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.FieldRegistry;
import com.fatemagecraft.field.WorkshopBlockEntity;
import com.fatemagecraft.field.WorkshopService;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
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

import java.util.UUID;

/**
 * A Magical Energy Reactor of the El-Melloi Supreme Mystic Code. TYPE-MOON wiki ("El-Melloi Supreme
 * Mystic Code", "Magical Energy Reactor"): three reactors giving "an inexhaustible supply of Magical
 * Energy", made from the parts of an Age-of-Gods Ether Clump found in Albion (six parts, two to a
 * reactor); Kayneth still powered his Hyatt Hotel workshop with them. A Supreme Mystic Code symbolises
 * a Lord's family.
 *
 * <p>Placed inside its owner's Workshop, while the owner holds the Grand rank, each reactor pours
 * {@value #POUR} prana a second into each of the owner's Bounded Fields there, and as much Mana into
 * the owner while they stand inside. Its look is a gap-fill: the wiki describes none.
 * [gap-fill: the Grand rank as the Lord's standing, the amounts]
 */
public class EnergyReactorBlockEntity extends BlockEntity {
    public static final float POUR = 20f;
    private @Nullable UUID owner;

    public EnergyReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENERGY_REACTOR.get(), pos, state);
    }

    public void claim(ServerPlayer p) { owner = p.getUUID(); setChanged(); }
    public @Nullable UUID owner() { return owner; }

    private @Nullable ServerPlayer ownerOnline(ServerLevel level) {
        return owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
    }

    /** Whether the reactor runs: in its owner's Workshop, and the owner a Grand. */
    public boolean working(ServerLevel level) {
        ServerPlayer p = ownerOnline(level);
        return p != null && Admission.state(p).magusRank() == MagusRank.GRAND && FieldRegistry.workshopOf(level, owner, worldPosition) != null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EnergyReactorBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % 20 != 0) return;
        be.pour(sl);
    }

    /** One second's output. Public for tests. */
    public void pour(ServerLevel level) {
        if (!working(level)) return;
        WorkshopBlockEntity w = FieldRegistry.workshopOf(level, owner, worldPosition);
        for (BoundedFieldBlockEntity f : FieldRegistry.fields(level))
            if (!f.isRemoved() && owner.equals(f.owner()) && w.contains(f.getBlockPos())) f.setPrana(f.prana() + POUR);
        ServerPlayer p = ownerOnline(level);
        if (WorkshopService.inside(p) == w) {
            MagusData d = ModAttachments.get(p);
            d.setMana(d.mana() + POUR);
            MagusSync.sendNow(p);
        }
        if (level.getGameTime() % 60 == 0) MagicFx.motes(level, Vec3.atCenterOf(worldPosition).add(0, 0.4, 0), 4, 0.25, 0.02, 0x9CE8FF);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
    }
}
