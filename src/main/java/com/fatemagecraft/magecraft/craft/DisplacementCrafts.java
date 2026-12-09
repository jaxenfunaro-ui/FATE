package com.fatemagecraft.magecraft.craft;

import com.fatemagecraft.field.Displacement;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * The crafts of Displacement (置換), "a practice of substituting something with something else" (TYPE-MOON wiki,
 * "Displacement Magecraft"). Shape Replacement is its common basic; the door and projectile crafts are the Ainsworth's
 * (see {@link Displacement}), learnt only from their grimoire.
 */
public final class DisplacementCrafts {
    private DisplacementCrafts() {}

    static void fail(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }

    static @Nullable BlockPos lookedAt(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1f).scale(Transmutation.REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    /**
     * Shape Replacement, one of Displacement's basics: it replaces an object's shape with another, "such as a spoon into
     * a fork". "Derived from Alchemy", it shares {@link Transmutation}'s exchange, and "the replacement will always
     * suffer from degradation": a spoon swapped with a fork, back and forth, ends as "a warped metallic spatula".
     * <ul>
     *   <li>A tool in the main hand becomes the next tool of its material (pickaxe, axe, shovel, hoe, sword), worn by
     *       {@link #WEAR} of its durability; the swap that wears it out leaves only {@link #scrap} of it.</li>
     *   <li>Otherwise the block looked at changes shape: a full block takes the stair shape of Transmutation's table
     *       (a quarter of it lost), and stairs fall back to a full block a step lower ({@link #LOWER}), until all that
     *       is left is gravel or a slab, which no longer swaps.</li>
     * </ul>
     * Canon says there are "very few who use this": common, low magecraft, written in the ordinary grimoires.
     * <p>
     * [gap-fill] The tool cycle, {@link #WEAR}, the scrap, the {@link #LOWER} ladder, and the cost of 8 prana.
     */
    public static final class ShapeReplacement extends SignatureCraft {
        /** [gap-fill] Each swap wears a quarter of the tool: the fourth ruins a fresh one. */
        public static final float WEAR = 0.25f;
        private static final List<String> SHAPES = List.of("pickaxe", "axe", "shovel", "hoe", "sword");
        private static final List<String> MATERIALS = List.of("wooden", "stone", "copper", "iron", "golden", "diamond", "netherite");
        /** [gap-fill] Stairs fall back to the full block a step lower; gravel and slabs are the ruined ends. */
        private static final Map<Block, Block> LOWER = Map.of(
                Blocks.STONE_BRICK_STAIRS, Blocks.STONE, Blocks.STONE_STAIRS, Blocks.COBBLESTONE,
                Blocks.COBBLESTONE_STAIRS, Blocks.GRAVEL, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);

        public ShapeReplacement() {
            super(null, null, 8f, 12f, Target.SELF);
        }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (swapTool(caster, level)) return;
            BlockPos pos = lookedAt(caster);
            if (pos == null || !swapBlock(caster, level, pos)) fail(caster, "message.fatemagecraft.shape_cannot");
        }

        /** The next tool of {@code item}'s material, or null if it is no tool of the cycle. */
        public static @Nullable Item nextShape(Item item) {
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            int cut = path.indexOf('_');
            if (cut < 0 || !MATERIALS.contains(path.substring(0, cut))) return null;
            int i = SHAPES.indexOf(path.substring(cut + 1));
            if (i < 0) return null;
            for (int k = 1; k < SHAPES.size(); k++) {
                var next = BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(
                        path.substring(0, cut + 1) + SHAPES.get((i + k) % SHAPES.size())));
                if (next.isPresent()) return next.get();
            }
            return null;
        }

        /** What is left of a worn-out tool: a nugget of its metal, or its haft. */
        public static Item scrap(Item tool) {
            String path = BuiltInRegistries.ITEM.getKey(tool).getPath();
            if (path.startsWith("iron_")) return Items.IRON_NUGGET;
            if (path.startsWith("golden_")) return Items.GOLD_NUGGET;
            if (path.startsWith("copper_")) return Items.COPPER_NUGGET;
            return Items.STICK;
        }

        /** Swaps the main-hand tool's shape; true if it held one. Public for tests. */
        public static boolean swapTool(ServerPlayer p, ServerLevel level) {
            ItemStack held = p.getMainHandItem();
            Item next = held.isDamageableItem() ? nextShape(held.getItem()) : null;
            if (next == null) return false;
            ItemStack made = held.transmuteCopy(next);
            int worn = made.getDamageValue() + Math.max(1, (int) Math.ceil(made.getMaxDamage() * WEAR));
            boolean ruined = worn >= made.getMaxDamage();
            if (ruined) made = new ItemStack(scrap(held.getItem()));
            else made.setDamageValue(worn);
            p.setItemInHand(InteractionHand.MAIN_HAND, made);
            Displacement.shimmer(level, p.position().add(0, p.getBbHeight() * 0.6, 0));
            level.playSound(null, p, ruined ? SoundEvents.ITEM_BREAK.value() : SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.3f);
            p.sendOverlayMessage(Component.translatable(ruined ? "message.fatemagecraft.shape_ruined" : "message.fatemagecraft.shape_replaced",
                    made.getHoverName()).withStyle(ruined ? ChatFormatting.GRAY : ChatFormatting.GOLD));
            return true;
        }

        /** What the block {@code b} becomes, or null if it has no other shape. */
        public static @Nullable Block nextShape(Block b) {
            if (LOWER.containsKey(b)) return LOWER.get(b);
            Transmutation.Recipe r = Transmutation.recipe(b.asItem());
            return r != null && r.in() == 1 && r.out() == 1 && r.result().get() instanceof BlockItem bi ? bi.getBlock() : null;
        }

        /** Swaps the shape of the block at {@code pos}; true if it had another. Public for tests. */
        public static boolean swapBlock(ServerPlayer p, ServerLevel level, BlockPos pos) {
            Block next = nextShape(level.getBlockState(pos).getBlock());
            if (next == null || !level.mayInteract(p, pos)) return false;
            level.setBlockAndUpdate(pos, next.defaultBlockState());
            Displacement.shimmer(level, Vec3.atCenterOf(pos));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.8f, 1.3f);
            return true;
        }
    }

    /**
     * The Ainsworth "change the relations of doors and windows in a building": the caster marks one door, then another,
     * and for a while whoever walks into either steps out of the other at once. Same dimension, up to
     * {@link Displacement#DOOR_RANGE} apart.
     * <p>
     * [gap-fill] Doors only (windows have no block to mark), the range and duration in {@link Displacement}, and the
     * cost of 15 prana a mark.
     */
    public static final class DoorDisplacement extends SignatureCraft {
        public DoorDisplacement() {
            super(null, null, 15f, 25f, Target.SELF);
        }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            BlockPos hit = lookedAt(caster);
            BlockPos door = hit == null ? null : Displacement.door(level, hit);
            if (door == null) { fail(caster, "message.fatemagecraft.door_not_door"); return; }
            String key = switch (Displacement.markDoor(level, caster, door)) {
                case MARKED -> "message.fatemagecraft.door_marked";
                case LINKED -> "message.fatemagecraft.door_linked";
                case TOO_FAR -> "message.fatemagecraft.door_too_far";
            };
            caster.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.AQUA));
        }
    }

    /**
     * The Ainsworth place "hostile projectiles behind the enemy": for a short guard, whatever is shot at the caster is
     * set behind its shooter, still flying, now at them.
     * <p>
     * [gap-fill] The guard's length ({@link Displacement#GUARD_TICKS}) and the cost of 20 prana.
     */
    public static final class ProjectileDisplacement extends SignatureCraft {
        public ProjectileDisplacement() {
            super(null, null, 20f, 25f, Target.SELF);
        }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            Displacement.guard(caster);
            caster.sendOverlayMessage(Component.translatable("message.fatemagecraft.displacement_guard").withStyle(ChatFormatting.AQUA));
        }
    }
}
