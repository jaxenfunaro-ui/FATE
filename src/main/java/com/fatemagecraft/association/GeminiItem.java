package com.fatemagecraft.association;

import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Gemini, "Denied Uniqueness": the Meluastea family's Supreme Mystic Code (TYPE-MOON wiki,
 * "Karmaglyph Meluastea Deluc"). Old machinery kept in a suitcase; the Lord pricks his elbow on it to
 * put blood into glass tubes, and with that blood it applies Alteration and copies nearly any inanimate
 * object. Unlike Projection it does not make things from nothing: a copy needs an equal amount of
 * material. Its copies work better and last longer than Projections, and it can hold analysed data
 * for years.
 *
 * <ul>
 *   <li>Only a magus of the Grand rank can work it [gap-fill: the Lord's standing].</li>
 *   <li>Sneak-use with an item in the other hand: it is analysed and its data kept.</li>
 *   <li>Use: a lasting copy of the analysed item, paid with the materials of one crafting of it (the
 *       "equal amount of material"), a vial of blood and {@value #LEVELS} levels. Items no recipe makes,
 *       and the unique ones, cannot be copied.</li>
 * </ul>
 * [gap-fill: the recipe as the measure of material, the costs]
 */
public class GeminiItem extends Item {
    public static final int LEVELS = 3;

    public GeminiItem(Properties p) { super(p); }

    /** Never copied: things the canon makes unique, or that are made only by rite. */
    private static Set<Item> unique() {
        return Set.of(ModItems.SEVENTH_SCRIPTURE.get(), ModItems.RINS_PENDANT.get(), ModItems.FRAGARACH.get(),
                ModItems.ORIGIN_BULLET_ITEM.get(), ModItems.GEMINI.get(), ModItems.MAGIC_CREST.get());
    }

    public static ItemStack analysed(ItemStack gemini) {
        var t = gemini.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return t.read("analysed", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack gemini = player.getItemInHand(hand);
        if (Admission.state(sp).magusRank() != MagusRank.GRAND) {
            sp.sendSystemMessage(Component.translatable("message.fatemagecraft.gemini_lords_only").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }
        if (sp.isShiftKeyDown()) {
            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            return analyse(sp, gemini, other) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        }
        return copy(sp, gemini) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Analyses {@code target}. Public for tests. */
    public static boolean analyse(ServerPlayer p, ItemStack gemini, ItemStack target) {
        if (target.isEmpty() || unique().contains(target.getItem())) return false;
        ItemStack one = target.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, gemini, t -> t.store("analysed", ItemStack.OPTIONAL_CODEC, one));
        p.level().playSound(null, p, SoundEvents.UI_LOOM_SELECT_PATTERN, SoundSource.PLAYERS, 1f, 1.2f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.gemini_analysed", one.getHoverName()).withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** Makes one copy of the analysed item, if the materials, blood and levels are there. Public for tests. */
    public static boolean copy(ServerPlayer p, ItemStack gemini) {
        ItemStack model = analysed(gemini);
        List<Ingredient> materials = model.isEmpty() ? null : materials(p.level(), model);
        ItemStack blood = find(p, ModItems.BLOOD_VIAL.get());
        String refusal = model.isEmpty() ? "message.fatemagecraft.gemini_nothing"
                : materials == null ? "message.fatemagecraft.gemini_no_pattern"
                : blood.isEmpty() ? "message.fatemagecraft.gemini_no_blood"
                : p.experienceLevel < LEVELS ? "message.fatemagecraft.gemini_no_levels"
                : !take(p, materials, true) ? "message.fatemagecraft.gemini_no_material" : null;
        if (refusal != null) {
            p.sendSystemMessage(Component.translatable(refusal).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        take(p, materials, false);
        blood.shrink(1);
        p.giveExperienceLevels(-LEVELS);
        ItemStack out = model.copy();
        if (!p.getInventory().add(out)) p.spawnAtLocation(p.level(), out);
        MagicFx.glyphs(p.level(), p.position().add(0, 1, 0), 10, 0.4, 0x9CE8FF);
        p.level().playSound(null, p, SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1f, 1.1f);
        return true;
    }

    /** The ingredients of a crafting recipe that makes {@code model}, or null if none does. */
    static @Nullable List<Ingredient> materials(ServerLevel level, ItemStack model) {
        var ctx = SlotDisplayContext.fromLevel(level);
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            var recipe = holder.value();
            if (recipe.getType() != RecipeType.CRAFTING || recipe.placementInfo().isImpossibleToPlace()) continue;
            for (var display : recipe.display())
                if (display.result().resolveForFirstStack(ctx).is(model.getItem())) return recipe.placementInfo().ingredients();
        }
        return null;
    }

    /** Takes (or, with {@code dry}, only checks for) one item matching each ingredient. */
    private static boolean take(ServerPlayer p, List<Ingredient> materials, boolean dry) {
        var inv = p.getInventory();
        int[] used = new int[inv.getContainerSize()];
        List<int[]> picks = new ArrayList<>();
        for (Ingredient ing : materials) {
            int slot = -1;
            for (int i = 0; i < inv.getContainerSize() && slot < 0; i++)
                if (inv.getItem(i).getCount() > used[i] && ing.test(inv.getItem(i))) slot = i;
            if (slot < 0) return false;
            used[slot]++;
            picks.add(new int[]{slot});
        }
        if (!dry) for (int[] pick : picks) inv.getItem(pick[0]).shrink(1);
        return true;
    }

    private static ItemStack find(Player p, Item item) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).is(item)) return p.getInventory().getItem(i);
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        ItemStack a = analysed(stack);
        out.accept(a.isEmpty() ? Component.translatable("tooltip.fatemagecraft.gemini_empty").withStyle(ChatFormatting.DARK_GRAY)
                : Component.translatable("tooltip.fatemagecraft.gemini_holds", a.getHoverName()).withStyle(ChatFormatting.AQUA));
    }
}
