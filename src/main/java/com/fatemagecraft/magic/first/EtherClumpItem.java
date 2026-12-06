package com.fatemagecraft.magic.first;

import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magic.MagicService;
import com.fatemagecraft.magic.TrueMagic;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Ether Clump and the First Magic (TYPE-MOON wiki, "Ether", "First Magic", "Yumina"). An Ether Clump is
 * "a failed materialization attempt of Ether", "a clay-like substance"; "other than serving as a
 * conductor of magical energy, Ether Clump is completely useless", and creating one "is analogous to
 * creating 'Nothingness'", which ties it to the First Magic. The First is "related to the generation of
 * Ether Clumps", "possibly associated with the Denial of Nothingness", and is pictured as "a large
 * explosion of matter".
 * <ul>
 *   <li><b>Denial of Nothingness</b> (a craft of the First's Magician) makes {@value #MADE} Ether Clumps
 *       out of nothing.</li>
 *   <li>Where every other magus's clump stays clay, the First's Magician pressing one to a block makes
 *       it that block: matter where there was nothing. It costs {@value #MANA_PER_HARDNESS} mana per
 *       point of the block's hardness (at least one).</li>
 * </ul>
 * Gap-fills (approved by the user as "creation from nothing"): both workings, their numbers, which
 * blocks can be made (no unbreakable blocks, none that hold contents). Left out: shaped clumps sinking
 * back to clay, Ploy Kickshaws and the Yumina system, the clump's canon uses (Zabaniya, Leysritt).
 */
public class EtherClumpItem extends Item {
    public static final int MADE = 4;
    public static final float MANA_PER_HARDNESS = 5f;
    public static final int COLOR = TrueMagic.FIRST.color;
    private static final int ETHER = 0x4A2A66;   // Paracelsus's black-purple for Ether

    public EtherClumpItem(Properties p) { super(p); }

    private static boolean first(ServerPlayer p) {
        return MagicService.magicOf(p).equals(Optional.of(TrueMagic.FIRST));
    }

    /** Denial of Nothingness: Ether Clumps out of nothing. Public for tests. */
    public static boolean deny(ServerPlayer p) {
        if (!first(p)) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.first_not_yours").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (!MagicService.use(p, TrueMagic.FIRST, null)) return false;
        ServerLevel level = p.level();
        Vec3 at = p.getEyePosition().add(p.getViewVector(1f).scale(1.5));
        MagicFx.shockwave(level, at, 3f, COLOR);
        MagicFx.shards(level, at, 40, 0.4, ETHER);
        MagicFx.motes(level, at, 60, 0.5, 0.15, COLOR);   // an explosion of matter
        level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 0.5f);
        ItemStack clumps = new ItemStack(ModItems.ETHER_CLUMP.get(), MADE);
        p.getInventory().placeItemBackInInventory(clumps, net.minecraft.util.Prediction.SERVER_ONLY);
        return true;
    }

    /** What a clump pressed to {@code state} would become, or empty if it cannot. */
    static ItemStack matterOf(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0 || state.hasBlockEntity()) return ItemStack.EMPTY;
        Item item = state.getBlock().asItem();
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        // Sneaking on a ritual circle: the Root ritual (see Paths).
        if (p.isShiftKeyDown() && level.getBlockEntity(ctx.getClickedPos()) instanceof com.fatemagecraft.field.BoundedFieldBlockEntity be && be.anchor().ritual)
            return com.fatemagecraft.magic.Paths.rootRitual(p, ctx.getClickedPos(), false).isPresent() ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        if (!first(p)) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.ether_clump_clay").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        return materialize(p, level, ctx.getClickedPos(), ctx.getItemInHand()) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** The First's Magician turns one clump into the block at {@code pos}. Public for tests. */
    public static boolean materialize(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack clump) {
        BlockState state = level.getBlockState(pos);
        ItemStack matter = matterOf(level, pos, state);
        if (matter.isEmpty() || !first(p)) return false;
        MagusData d = ModAttachments.get(p);
        float cost = MANA_PER_HARDNESS * Math.max(1f, state.getDestroySpeed(level, pos));
        if (d.mana() < cost) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.ether_clump_mana").withStyle(ChatFormatting.GRAY));
            return false;
        }
        d.setMana(d.mana() - cost);
        clump.shrink(1);
        p.getInventory().placeItemBackInInventory(matter, net.minecraft.util.Prediction.SERVER_ONLY);
        MagicFx.shards(level, Vec3.atCenterOf(pos), 12, 0.2, COLOR);
        level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 1f, 1.2f);
        return true;
    }

    /** The First's craft. */
    public static final class Denial extends SignatureCraft {
        public Denial() { super(null, null, 20f, 20f, Target.SELF); }
        @Override public void perform(ServerPlayer c, ServerLevel l, MagusData d, float m) { deny(c); }
    }
}
