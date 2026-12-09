package com.fatemagecraft.matou;

import com.fatemagecraft.registry.ModBlockEntities;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Crest Worms bred in a Worm Jar or the Matou pit. Canon: the worms "can evolve into several other
 * types" and Giant Worms are "cocooned in the pit"; how they breed is a gap-fill. Two or more worms
 * and one feed make one offspring every {@link #breedTicks}; the feed decides the breed:
 * meat a Crest Worm, glistering melon a healing worm, fermented spider eye a Lust Worm, bone a Spine Worm, string a
 * cocoon (a Giant Worm's in the pit, once it holds {@value #GIANT_WORMS} worms).
 */
public class WormNestBlockEntity extends BlockEntity {
    public static final int GIANT_WORMS = 32, OUTPUT_MAX = 16;

    private int worms;
    private ItemStack feed = ItemStack.EMPTY;
    private ItemStack output = ItemStack.EMPTY;
    private int progress;

    public WormNestBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WORM_NEST.get(), pos, state);
    }

    public boolean pit() { return getBlockState().getBlock() instanceof WormNestBlock b && b.pit; }
    public int capacity() { return pit() ? 64 : 16; }
    public int breedTicks() { return pit() ? 200 : 600; }
    public int worms() { return worms; }
    public ItemStack feed() { return feed; }
    public ItemStack output() { return output; }

    /** What this feed breeds here, or null if worms will not eat it. */
    public @Nullable Item offspring(ItemStack food) {
        if (food.is(ItemTags.MEAT)) return ModItems.CREST_WORM.get();
        if (food.is(Items.GLISTERING_MELON_SLICE)) return ModItems.HEALING_WORM.get();
        if (food.is(Items.FERMENTED_SPIDER_EYE)) return ModItems.LUST_WORM.get();
        if (food.is(Items.BONE)) return ModItems.SPINE_WORM.get();
        if (food.is(Items.STRING)) return pit() && worms >= GIANT_WORMS ? ModItems.GIANT_WORM_COCOON.get() : ModItems.WORM_COCOON.get();
        return null;
    }

    public boolean addWorm() {
        if (worms >= capacity()) return false;
        worms++;
        changed();
        return true;
    }

    public boolean takeWorm() {
        if (worms <= 0) return false;
        worms--;
        changed();
        return true;
    }

    public boolean setFeed(ItemStack food) {
        if (!feed.isEmpty() || offspring(food) == null) return false;
        feed = food.copyWithCount(1);
        changed();
        return true;
    }

    public ItemStack takeOutput() {
        ItemStack out = output;
        output = ItemStack.EMPTY;
        changed();
        return out;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WormNestBlockEntity be) {
        be.tick((ServerLevel) level);
    }

    public void tick(ServerLevel level) {
        if (feed.isEmpty() || worms < 2) { progress = 0; return; }
        if (++progress < breedTicks()) return;
        progress = 0;
        Item child = offspring(feed);
        if (child == null) { feed = ItemStack.EMPTY; changed(); return; }
        if (child == ModItems.CREST_WORM.get()) {
            if (!addWorm()) return;   // full: the feed waits
        } else {
            if (!output.isEmpty() && (!output.is(child) || output.getCount() >= OUTPUT_MAX)) return;
            output = output.isEmpty() ? new ItemStack(child) : output.copyWithCount(output.getCount() + 1);
        }
        feed = ItemStack.EMPTY;
        changed();
        Vec3 at = Vec3.atCenterOf(worldPosition);
        MagicFx.curse(level, at, 8, 0.3, 0.01);
        level.playSound(null, worldPosition, SoundEvents.SILVERFISH_AMBIENT, SoundSource.BLOCKS, 0.7f, 0.6f);
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        worms = input.getIntOr("worms", 0);
        progress = input.getIntOr("progress", 0);
        feed = input.read("feed", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        output = input.read("output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("worms", worms);
        output.putInt("progress", progress);
        if (!feed.isEmpty()) output.store("feed", ItemStack.OPTIONAL_CODEC, feed);
        if (!this.output.isEmpty()) output.store("output", ItemStack.OPTIONAL_CODEC, this.output);
    }

    /** Spills the worms, feed and brood however the block goes. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level == null || level.isClientSide()) return;
        if (worms > 0) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, new ItemStack(ModItems.CREST_WORM.get(), worms));
        if (!feed.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, feed);
        if (!output.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, output);
    }
}
