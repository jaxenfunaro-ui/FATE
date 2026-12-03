package com.fatemagecraft.matou;

import com.fatemagecraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/** The main-body worm: whose soul it holds. Destroyed, it takes them with it. */
public class SoulWormBlockEntity extends BlockEntity {
    private @Nullable UUID owner;

    public SoulWormBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOUL_WORM.get(), pos, state);
    }

    public @Nullable UUID owner() { return owner; }

    public void setOwner(UUID id) { owner = id; setChanged(); }

    /** However the block goes (a blow, an explosion, a command), the soul in it dies, unless its owner took it up. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (owner == null || !(level instanceof ServerLevel sl) || !(sl.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer p)) return;
        if (WormBody.state(p).soul().equals(Optional.of(GlobalPos.of(sl.dimension(), pos)))) WormBody.die(p);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.getString("owner").map(UUID::fromString).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (owner != null) output.putString("owner", owner.toString());
    }
}
