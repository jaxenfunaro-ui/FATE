package com.fatemagecraft.grail;

import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * The Book of False Attendant (偽臣の書), Shinji Matou's (TYPE-MOON wiki "Shinji Matou", "Book of False Attendant"):
 * Sakura spent a Command Spell to make it, handing her right to command Rider to Shinji, who has no working circuits;
 * through it he commanded Rider while Sakura stayed her Master and went on supplying her. It burned when Rider was
 * lost. The Matou made the Command Spells, and the book is their stand-in, written with a Crest Worm.
 * <ul>
 *   <li>Made by a Command Spell ({@link CommandSpells.Order#FALSE_ATTENDANT}): a Master with a contracted Servant, a
 *       book and a Crest Worm spends a seal; the book names its Master.</li>
 *   <li>Whoever else carries it is obeyed: the Servant follows and defends them
 *       ({@link ServantEntity#leader}); used, the Servant releases its Noble Phantasm at their order, the true Master
 *       paying; used sneaking, the book's one stroke calls the Servant to them, as a Command Spell's "come".</li>
 *   <li>It burns when the contract it names ends.</li>
 * </ul>
 * Gap-fills (step 16): the making's form (a book and a Crest Worm in the inventory), the book holding a single stroke
 * and only the order "come" ("fewer orders" than a Master's three), the release at its holder's order, the book
 * commanding only while carried, the Master's own use of it doing nothing.
 */
public class FalseAttendantBook extends Item {
    private static final String MASTER = "master", STROKES = "strokes";
    public static final int COLOR = 0x6A3A8A;

    public FalseAttendantBook(Properties p) { super(p.stacksTo(1)); }

    /** The book made by {@code master}'s Command Spell; empty if they lack a book or a Crest Worm. Public for tests. */
    public static ItemStack make(ServerPlayer master) {
        var inv = master.getInventory();
        int book = -1, worm = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (book < 0 && inv.getItem(i).is(Items.BOOK)) book = i;
            if (worm < 0 && inv.getItem(i).is(ModItems.CREST_WORM.get())) worm = i;
        }
        if (book < 0 || worm < 0) return ItemStack.EMPTY;
        inv.getItem(book).shrink(1);
        inv.getItem(worm).shrink(1);
        ItemStack s = new ItemStack(ModItems.BOOK_OF_FALSE_ATTENDANT.get());
        CompoundTag t = new CompoundTag();
        t.putString(MASTER, master.getUUID().toString());
        t.putInt(STROKES, 1);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        MagicFx.curse(master.level(), master.position().add(0, 1, 0), 20, 0.3, 0.03);   // the worm sinking into the pages
        MagicFx.glyphs(master.level(), master.position().add(0, 1, 0), 14, 0.4, COLOR);
        master.level().playSound(null, master, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.6f);
        return s;
    }

    private static CompoundTag tag(ItemStack s) { return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag(); }

    private static ServerPlayer master(ServerLevel level, ItemStack s) {
        String id = tag(s).getStringOr(MASTER, "");
        return id.isEmpty() ? null : level.getServer().getPlayerList().getPlayer(UUID.fromString(id));
    }

    public static int strokes(ItemStack s) { return tag(s).getIntOr(STROKES, 0); }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        if (owner.tickCount % 20 != 0 || !(owner instanceof ServerPlayer holder)) return;
        ServerPlayer m = master(level, stack);
        if (m == null) return;   // the Master is away: nothing to name
        if (!Servants.bond(m).bound()) {   // the contract it names is gone: the book burns
            stack.setCount(0);
            MagicFx.curse(level, holder.position().add(0, 1, 0), 24, 0.3, 0.04);
            holder.sendOverlayMessage(Component.translatable("message.fatemagecraft.false_attendant_burns").withStyle(ChatFormatting.DARK_PURPLE));
            return;
        }
        ServantEntity e = Servants.body(m);
        if (e != null && holder != m) e.commandBy(holder, level.getGameTime() + 40);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer holder) || !(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        ServerPlayer m = master(sl, stack);
        if (m == null || m == holder) return InteractionResult.PASS;
        ServantEntity e = Servants.body(m);
        if (holder.isShiftKeyDown()) {   // the book's one stroke: come to me
            if (strokes(stack) <= 0 || e == null && Servants.materialize(m) == null) {
                holder.sendOverlayMessage(Component.translatable("message.fatemagecraft.false_attendant_spent").withStyle(ChatFormatting.GRAY));
                return InteractionResult.FAIL;
            }
            e = Servants.body(m);
            e.teleportTo(holder.getX(), holder.getY(), holder.getZ());
            e.commandBy(holder, sl.getGameTime() + 40);
            CompoundTag t = tag(stack);
            t.putInt(STROKES, strokes(stack) - 1);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
            MagicFx.glyphs(sl, e.position().add(0, 1, 0), 18, 0.5, COLOR);
            holder.sendOverlayMessage(Component.translatable("message.fatemagecraft.false_attendant_come").withStyle(ChatFormatting.DARK_PURPLE));
            return InteractionResult.SUCCESS_SERVER;
        }
        return Servants.releaseNoblePhantasm(m, holder) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }
}
