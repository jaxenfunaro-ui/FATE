package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.JewelContext;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.OdVessel;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Transmutation, the core of Western alchemy. TYPE-MOON wiki ("Alchemy"): alchemy is "the
 * manipulation of the flow of matter"; Transmutation is "the process of changing one thing to
 * something else, such as elements, shapes, materials", "changing something solid to either liquid
 * or gas", and "can convert resources into magical energy or items"; base metals are turned into
 * gold. In Displacement "whatever is swapped suffers some form of degradation" (equivalent exchange).
 *
 * <ul>
 *   <li>Material in the main hand: worked by the recipe table, up to {@code 8 × mystery}
 *       results a cast. Shape replacement (ingot to nuggets, block to stairs), base to noble metal,
 *       cinnabar to mercury.</li>
 *   <li>Sneaking with a gem (any Od vessel) in the off hand: the material becomes prana in the gem,
 *       at half its prana value (the exchange's loss).</li>
 *   <li>Empty hand, looking at a block: a change of state. Ice melts, water boils away, stone melts
 *       to lava, lava sets as obsidian.</li>
 * </ul>
 * Gap-fills: the recipe table, ratios, prana values and costs; the Mineralogy department.
 */
public final class Transmutation extends SignatureCraft {
    public static final float BASE_COST = 10f;
    public static final float EXCHANGE_LOSS = 0.5f;
    public static final double REACH = 5.0;
    private static final int COLOR = 0xE6C25A;

    /** One transmutation: {@code in} of the input make {@code out} of the result, at {@code prana} each. */
    public record Recipe(int in, Supplier<Item> result, int out, float prana) {}

    /** The recipe for {@code item}, or null. */
    public static @Nullable Recipe recipe(Item item) { return Tables.RECIPES.get(item); }

    /** Prana {@code item} is worth as magical energy before the exchange's loss, or null. */
    public static @Nullable Float pranaValue(Item item) { return Tables.PRANA_VALUE.get(item); }

    /** Built on first use: mod items do not exist yet when the craft is registered. */
    private static final class Tables {
    static final Map<Item, Recipe> RECIPES = Map.ofEntries(
            // base to noble ("turn base metals ... into actual gold"); the ratios are the exchange's loss
            Map.entry(Items.COPPER_INGOT, new Recipe(3, () -> Items.IRON_INGOT, 1, 4f)),
            Map.entry(Items.IRON_INGOT, new Recipe(4, () -> Items.GOLD_INGOT, 1, 12f)),
            Map.entry(ModItems.CINNABAR.get(), new Recipe(1, ModItems.MERCURY, 1, 3f)),
            // shape replacement ("from a spork to a fork"): one form of a material into another
            Map.entry(Items.GOLD_INGOT, new Recipe(1, () -> Items.GOLD_NUGGET, 8, 1f)),
            Map.entry(Items.STONE, new Recipe(1, () -> Items.STONE_STAIRS, 1, 1f)),
            Map.entry(Items.COBBLESTONE, new Recipe(1, () -> Items.COBBLESTONE_STAIRS, 1, 1f)),
            Map.entry(Items.STONE_BRICKS, new Recipe(1, () -> Items.STONE_BRICK_STAIRS, 1, 1f)),
            Map.entry(Items.OAK_PLANKS, new Recipe(1, () -> Items.OAK_STAIRS, 1, 1f)));

    /** Prana a material is worth when transmuted into magical energy (before the exchange's loss). */
    static final Map<Item, Float> PRANA_VALUE = Map.ofEntries(
            Map.entry(Items.DIAMOND, 40f), Map.entry(Items.EMERALD, 30f), Map.entry(Items.GOLD_INGOT, 10f),
            Map.entry(Items.IRON_INGOT, 3f), Map.entry(Items.COPPER_INGOT, 1f), Map.entry(Items.AMETHYST_SHARD, 2f),
            Map.entry(Items.LAPIS_LAZULI, 2f), Map.entry(Items.QUARTZ, 2f), Map.entry(Items.REDSTONE, 1f));
    }

    public Transmutation() {
        super(null, null, BASE_COST, 20f, Target.SELF);
    }

    /** Chanted: the cost grows with the batch, so gold is dear. */
    @Override
    public float castCost(CastContext.Preview preview) {
        ItemStack held = preview.caster().getMainHandItem();
        Recipe r = recipe(held.getItem());
        if (r == null || preview.caster().isShiftKeyDown()) return BASE_COST;
        int batch = batch(held, r, CastContext.mystery(preview.data(), preview.aria()));
        return Math.max(BASE_COST, r.prana() * batch);
    }

    @Override
    public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
        transmute(caster, level, mystery, InteractionHand.MAIN_HAND);
    }

    /** From a gem (held in the main hand) the material is taken from the off hand. */
    @Override
    public void discharge(JewelContext ctx) {
        transmute(ctx.caster(), ctx.level(), 1f + ctx.prana() / 100f, InteractionHand.OFF_HAND);
    }

    /** How many results one cast makes from {@code held}. */
    public static int batch(ItemStack held, Recipe r, float mystery) {
        int max = Math.max(1, Mth.floor(8 * mystery));
        return Math.min(max, held.getCount() / r.in());
    }

    public static void transmute(ServerPlayer p, ServerLevel level, float mystery, InteractionHand hand) {
        ItemStack held = p.getItemInHand(hand);
        Vec3 at = p.position().add(0, p.getBbHeight() * 0.6, 0);
        if (held.isEmpty()) {
            if (!changeState(p, level)) fail(p, "message.fatemagecraft.transmute_nothing");
            return;
        }
        ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (p.isShiftKeyDown() && other.getItem() instanceof OdVessel vessel) {
            toPrana(p, level, held, other, vessel, at);
            return;
        }
        Recipe r = recipe(held.getItem());
        if (r == null) { fail(p, "message.fatemagecraft.transmute_cannot"); return; }
        int n = batch(held, r, mystery);
        if (n <= 0) { fail(p, "message.fatemagecraft.transmute_too_few"); return; }
        Component from = held.getHoverName();
        held.shrink(n * r.in());
        ItemStack made = new ItemStack(r.result().get(), n * r.out());
        Component to = made.getHoverName();
        if (!p.getInventory().add(made)) p.spawnAtLocation(level, made);
        MagicFx.sparks(level, at, 14, 0.3, 0.3, 0.3, COLOR);
        MagicFx.motes(level, at, 10, 0.3, 0.03, COLOR);
        level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.2f);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.transmuted", from, n * r.out(), to).withStyle(ChatFormatting.GOLD));
    }

    private static void toPrana(ServerPlayer p, ServerLevel level, ItemStack held, ItemStack gem, OdVessel vessel, Vec3 at) {
        Float value = pranaValue(held.getItem());
        if (value == null) { fail(p, "message.fatemagecraft.transmute_no_prana"); return; }
        float each = value * EXCHANGE_LOSS;
        float room = vessel.capacity(gem) - vessel.storedOd(gem);
        int n = Math.min(held.getCount(), Mth.floor(room / each));
        if (n <= 0) { fail(p, "message.fatemagecraft.transmute_gem_full"); return; }
        held.shrink(n);
        vessel.setStoredOd(gem, vessel.storedOd(gem) + n * each);
        MagicFx.motes(level, at, 16, 0.3, 0.04, 0x8FD8FF);
        level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.transmuted_prana", Mth.floor(n * each)).withStyle(ChatFormatting.AQUA));
    }

    /** A change of state in the block looked at; true if anything changed. */
    public static boolean changeState(ServerPlayer p, ServerLevel level) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getViewVector(1f).scale(REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, p));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = hit.getBlockPos();
        BlockState next = stateChange(level, pos);
        if (next == null || !level.mayInteract(p, pos)) return false;
        level.setBlockAndUpdate(pos, next);
        Vec3 c = Vec3.atCenterOf(pos);
        MagicFx.sparks(level, c, 12, 0.4, 0.4, 0.4, COLOR);
        MagicFx.motes(level, c, 12, 0.4, 0.05, next.isAir() ? 0xDDE6EE : COLOR);
        level.playSound(null, pos, next.isAir() ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8f, 1.1f);
        return true;
    }

    /** What the block at {@code pos} becomes: solid to liquid, liquid to gas, molten rock to stone. */
    public static @Nullable BlockState stateChange(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        var fluid = level.getFluidState(pos);
        if (fluid.isSource() && fluid.is(Fluids.WATER) && s.is(Blocks.WATER)) return Blocks.AIR.defaultBlockState();
        if (fluid.isSource() && fluid.is(Fluids.LAVA)) return Blocks.OBSIDIAN.defaultBlockState();
        if (s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE) || s.is(Blocks.SNOW_BLOCK)) return Blocks.WATER.defaultBlockState();
        if (s.is(Blocks.STONE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.DEEPSLATE) || s.is(Blocks.NETHERRACK)) return Blocks.LAVA.defaultBlockState();
        return null;
    }

    private static void fail(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }
}
