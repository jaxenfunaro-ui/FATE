package com.fatemagecraft.eye;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * A player's eye slot: the Mystic Eye item they wear, and whether it is open. Only the eye is
 * saved; nobody wakes up with their eyes open. Synced to everyone tracking the player so the glow
 * shows.
 */
public record EyeState(ItemStack eye, boolean active) {
    public static final EyeState EMPTY = new EyeState(ItemStack.EMPTY, false);

    public static final MapCodec<EyeState> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("eye", ItemStack.EMPTY).forGetter(EyeState::eye)
    ).apply(i, eye -> new EyeState(eye, false)));

    public static final StreamCodec<RegistryFriendlyByteBuf, EyeState> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, EyeState::eye,
            ByteBufCodecs.BOOL, EyeState::active,
            EyeState::new);

    public EyeState withEye(ItemStack stack) {
        return new EyeState(stack.copy(), active && !stack.isEmpty());
    }

    public EyeState withActive(boolean on) {
        return new EyeState(eye, on);
    }
}
