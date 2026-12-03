package com.fatemagecraft.matou;

import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * The Matou's alchemy notes, kept in the house's library. Canon (TYPE-MOON wiki, "Shinji Matou"):
 * Shinji, whose circuits never worked, still knows alchemy that does not need magical energy.
 * What it does is a gap-fill: held with a material in the other hand, it works one item of it the
 * way a furnace would (ore to metal, sand to glass), with no prana, so anyone can use it.
 */
public class AlchemyNotesItem extends Item {
    private static final RecipeManager.CachedCheck<SingleRecipeInput, ? extends net.minecraft.world.item.crafting.AbstractCookingRecipe> SMELT =
            RecipeManager.createCheck(RecipeType.SMELTING);

    public AlchemyNotesItem(Properties p) { super(p); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return transmute(sl, player, player.getItemInHand(other)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Works one item of {@code material}; false if alchemy has nothing to make of it. */
    public static boolean transmute(ServerLevel level, Player player, ItemStack material) {
        if (material.isEmpty()) return false;
        SingleRecipeInput input = new SingleRecipeInput(material);
        var recipe = SMELT.getRecipeFor(input, level).orElse(null);
        if (recipe == null) return false;
        ItemStack out = recipe.value().assemble(input);
        if (out.isEmpty()) return false;
        material.shrink(1);
        player.getInventory().placeItemBackInInventory(out, net.minecraft.util.Prediction.SERVER_ONLY);
        MagicFx.glyphs(level, player.position().add(0, 1.2, 0), 6, 0.3, 0xB89A5A);
        level.playSound(null, player, SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.7f, 1.2f);
        return true;
    }
}
