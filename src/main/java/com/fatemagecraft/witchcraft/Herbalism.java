package com.fatemagecraft.witchcraft;

import com.fatemagecraft.familiar.FamiliarCrafts;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Witchcraft's herbalism (TYPE-MOON wiki, "Black Magic": witchcraft covers "life, herbalism, medicines, curses,
 * karma ... and pharmaceuticals"). The Department of Botany is the faculty of witchcraft and pharmaceuticals; its
 * anti-aging medicine is in high demand, a major income for the department, so the Association buys it
 * ({@link #sell}). The witch's ointment lowers gravity to about a sixth (see {@code ModEffects.WITCH_OINTMENT}).
 * <p>
 * Brewing: a glass bottle used on a {@link WitchCauldronBlock} with heat beneath takes the first {@link #BREWS}
 * whose ingredients the witch carries.
 * <p>
 * Gap-fills: the herbs (mandrake root and belladonna, from the real flying-ointment recipes; canon names none),
 * that they come from wild grass, every recipe and the heat, the medicines' effects, {@link #PRICE}.
 */
public final class Herbalism {
    private Herbalism() {}

    public static final int PRICE = 16;
    private static final int GREEN = 0x6FA84A;

    public record Brew(ItemLike result, List<ItemLike> ingredients) {}

    public static final List<Brew> BREWS = List.of(
            new Brew(ModItems.ANTI_AGING_MEDICINE, List.of(ModItems.MANDRAKE_ROOT, ModItems.MANDRAKE_ROOT, ModItems.BELLADONNA, Items.GOLDEN_APPLE)),
            new Brew(ModItems.WITCH_OINTMENT, List.of(ModItems.BELLADONNA, ModItems.BELLADONNA, ModItems.MANDRAKE_ROOT, Items.SLIME_BALL)),
            new Brew(ModItems.HEALING_MEDICINE, List.of(ModItems.MANDRAKE_ROOT, Items.GLISTERING_MELON_SLICE)));

    /** Fire, a lit campfire, magma or lava under the cauldron. */
    public static boolean heated(ServerLevel level, BlockPos cauldron) {
        BlockState below = level.getBlockState(cauldron.below());
        return below.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(below) || below.is(Blocks.MAGMA_BLOCK) || below.is(Blocks.LAVA);
    }

    private static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory()) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static boolean carries(ServerPlayer p, Brew b) {
        if (p.hasInfiniteMaterials()) return true;
        return b.ingredients().stream().map(ItemLike::asItem).distinct()
                .allMatch(i -> count(p, i) >= b.ingredients().stream().filter(x -> x.asItem() == i).count());
    }

    /** Brews into the bottle the witch holds; returns what was brewed, or empty. */
    public static ItemStack brew(ServerPlayer p, ServerLevel level, BlockPos cauldron, ItemStack bottle) {
        if (!heated(level, cauldron)) { say(p, "message.fatemagecraft.herbalism_cold"); return ItemStack.EMPTY; }
        Brew b = BREWS.stream().filter(x -> carries(p, x)).findFirst().orElse(null);
        if (b == null) { say(p, "message.fatemagecraft.herbalism_nothing"); return ItemStack.EMPTY; }
        for (ItemLike i : b.ingredients()) FamiliarCrafts.consume(p, s -> s.is(i.asItem()), 1);
        bottle.consume(1, p);
        ItemStack out = new ItemStack(b.result());
        if (!p.getInventory().add(out.copy())) p.spawnAtLocation(level, out.copy());
        var at = net.minecraft.world.phys.Vec3.atCenterOf(cauldron).add(0, 0.6, 0);
        MagicFx.motes(level, at, 20, 0.3, 0.03, GREEN);
        level.playSound(null, cauldron, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1f, 0.8f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.herbalism_brewed", out.getHoverName()).withStyle(ChatFormatting.DARK_GREEN), true);
        return out;
    }

    /** The Association buys every anti-aging medicine the magus carries; returns the emeralds paid. */
    public static int sell(ServerPlayer p) {
        int sold = 0;
        for (ItemStack s : p.getInventory()) {
            if (!s.is(ModItems.ANTI_AGING_MEDICINE.get())) continue;
            sold += s.getCount();
            s.setCount(0);
        }
        if (sold == 0) return 0;
        ItemStack pay = new ItemStack(Items.EMERALD, sold * PRICE);
        if (!p.getInventory().add(pay)) p.spawnAtLocation(p.level(), pay);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.medicine_sold", sold, sold * PRICE).withStyle(ChatFormatting.GREEN));
        return sold * PRICE;
    }

    private static void say(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }
}
