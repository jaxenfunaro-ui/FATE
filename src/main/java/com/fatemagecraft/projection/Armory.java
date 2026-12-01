package com.fatemagecraft.projection;

import com.fatemagecraft.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The inner armory (Phase 9): every blade a Sword magus has grasped. "Every weapon the user has
 * seen" is recorded "at a glance", with its full history (TYPE-MOON wiki, Unlimited Blade Works),
 * so a record keeps the blade's enchantments and name but not its wear. Tracing draws on it.
 *
 * @param blades   recorded blades, oldest first, each a single undamaged stack
 * @param selected which one Tracing calls up when nothing is in view or in hand
 */
public record Armory(List<ItemStack> blades, int selected) {
    public static final Armory EMPTY = new Armory(List.of(), 0);
    /** Over a thousand for EMIYA; a cap keeps saves and sync small. */
    public static final int CAPACITY = 256;

    public static final MapCodec<Armory> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStack.CODEC.listOf().optionalFieldOf("blades", List.of()).forGetter(Armory::blades),
            Codec.INT.optionalFieldOf("selected", 0).forGetter(Armory::selected)
    ).apply(i, Armory::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Armory> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Armory::blades,
            ByteBufCodecs.VAR_INT, Armory::selected,
            Armory::new);

    /** The blade as the armory keeps it: one, unworn, not itself a copy or reinforced. */
    public static ItemStack normalize(ItemStack stack) {
        ItemStack copy = stack.copyWithCount(1);
        if (copy.isDamageableItem()) copy.setDamageValue(0);   // the wear goes, the item stays damageable
        copy.remove(ModDataComponents.PROJECTED.get());
        copy.remove(ModDataComponents.REINFORCED.get());
        // Volatile state is not part of a blade's identity: a Mystic Code's stored Od changes every
        // half-second while infused, and each change used to be recorded as a new blade until the
        // armory was full for good. Anvil cost and Overedge likewise.
        copy.remove(ModDataComponents.MYSTIC_CODE.get());
        copy.remove(net.minecraft.core.component.DataComponents.REPAIR_COST);
        copy.remove(ProjectionRegistry.OVEREDGE.get());
        return copy;
    }

    public boolean has(ItemStack stack) {
        ItemStack n = normalize(stack);
        return blades.stream().anyMatch(b -> ItemStack.isSameItemSameComponents(b, n));
    }

    /** This armory with {@code stack} recorded (unchanged if it already is, or full). */
    public Armory record(ItemStack stack) {
        if (stack.isEmpty() || has(stack) || blades.size() >= CAPACITY) return this;
        List<ItemStack> next = new ArrayList<>(blades);
        next.add(normalize(stack));
        return new Armory(List.copyOf(next), selected);
    }

    public ItemStack selectedBlade() {
        return blades.isEmpty() ? ItemStack.EMPTY : blades.get(Math.floorMod(selected, blades.size()));
    }

    public Armory cycle(int step) {
        return blades.isEmpty() ? this : new Armory(blades, Math.floorMod(selected + step, blades.size()));
    }

    public int size() {
        return blades.size();
    }
}
