package com.fatemagecraft.matou;

import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.familiar.FamiliarTypes;
import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A cocoon hatching for whoever set it down: a Blade Wing Worm from a Crest Worm cocoon (Kariya's
 * worms), a Giant Worm from a pit cocoon. Hatching times are gap-fills; it waits while its master is away.
 */
public class WormCocoonBlockEntity extends BlockEntity {
    private @Nullable UUID owner;
    private int age;

    public WormCocoonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WORM_COCOON.get(), pos, state);
    }

    public FamiliarKind hatches() {
        return getBlockState().getBlock() instanceof WormCocoonBlock b && b.giant ? FamiliarKind.GIANT_WORM : FamiliarKind.BLADE_WING_WORM;
    }

    public int hatchTicks() { return hatches() == FamiliarKind.GIANT_WORM ? 2400 : 1200; }

    public void setOwner(Player p) { owner = p.getUUID(); setChanged(); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WormCocoonBlockEntity be) {
        if (++be.age >= be.hatchTicks()) be.hatch((ServerLevel) level);
    }

    /** Hatches now if its master is here; returns the worm, or null. */
    public @Nullable FamiliarEntity hatch(ServerLevel level) {
        Player p = owner == null ? null : level.getPlayerByUUID(owner);
        if (p == null) return null;
        level.removeBlock(worldPosition, false);
        Vec3 at = Vec3.atBottomCenterOf(worldPosition);
        FamiliarEntity worm = FamiliarEntity.spawn(level, FamiliarTypes.of(hatches()), p, at);
        MagicFx.curse(level, at.add(0, 0.5, 0), 20, 0.4, 0.03);
        level.playSound(null, worldPosition, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.BLOCKS, 1f, 0.7f);
        return worm;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        age = input.getIntOr("age", 0);
        owner = input.getString("owner").map(UUID::fromString).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("age", age);
        if (owner != null) output.putString("owner", owner.toString());
    }
}
