package com.fatemagecraft.material;

import com.fatemagecraft.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Optional;

/** A Jewel Pendulum's link to its partner and the letter it has written out, waiting to be taken. */
public class JewelPendulumBlockEntity extends BlockEntity {
    private Optional<GlobalPos> partner = Optional.empty();
    private ItemStack letter = ItemStack.EMPTY;

    public JewelPendulumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.JEWEL_PENDULUM.get(), pos, state);
    }

    public Optional<GlobalPos> partner() { return partner; }
    public void setPartner(Optional<GlobalPos> p) { partner = p; setChanged(); }
    public ItemStack letter() { return letter; }
    public void setLetter(ItemStack s) { letter = s.copy(); setChanged(); }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        partner = input.read("partner", GlobalPos.CODEC);
        letter = input.read("letter", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        partner.ifPresent(p -> output.store("partner", GlobalPos.CODEC, p));
        if (!letter.isEmpty()) output.store("letter", ItemStack.OPTIONAL_CODEC, letter);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide() && !letter.isEmpty())
            net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, letter);
    }
}
