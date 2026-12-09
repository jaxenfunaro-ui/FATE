package com.fatemagecraft.grail;

import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.Level;

/**
 * A Noble Phantasm borrowed by Spiritual Evocation ({@link SpiritualEvocation}): a sword while it lasts, gone
 * when its time runs out. Excalibur, Unlimited Blade Works, Gáe Bolg, Bellerophon and Rule Breaker are released once and are spent; Invisible Air's wind can be let loose again
 * and again (Strike Air, every 3 s), and Tsubame Gaeshi, a technique, comes again every 8 s while the
 * borrowed Monohoshi Zao lasts. God Hand is never released: while it lasts it carries its magus through one
 * death, at full health, and is spent ({@link #godHand}). Gap-fills: the swords' strength, the cooldowns, a
 * magus borrowing one life of the twelve (not the armour against lesser blows).
 */
public class BorrowedPhantasmItem extends Item {
    public final NoblePhantasm np;

    public BorrowedPhantasmItem(Properties p, NoblePhantasm np) {
        super(p.sword(ToolMaterial.NETHERITE, np == NoblePhantasm.INVISIBLE_AIR ? 4f : 6f, -2.4f).stacksTo(1));
        this.np = np;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        if (np == NoblePhantasm.GOD_HAND) return InteractionResult.PASS;   // always at work, nothing to release
        if (p.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        np.release(p, p.getLookAngle(), e -> e == p || e instanceof ServantEntity s && s.master().map(p.getUUID()::equals).orElse(false));
        if (np.spentOnRelease()) {
            stack.shrink(1);
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.borrowed_spent", Component.translatable(np.key())).withStyle(ChatFormatting.GOLD));
        } else p.getCooldowns().addCooldown(stack, np == NoblePhantasm.TSUBAME_GAESHI ? 160 : 60);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** A magus about to die with a borrowed God Hand rises again, and it is spent; false if they have none. */
    public static boolean godHand(ServerPlayer p) {
        long now = p.level().getGameTime();
        for (ItemStack s : p.getInventory()) {
            Long until = s.get(ModDataComponents.BORROWED_UNTIL.get());
            if (!(s.getItem() instanceof BorrowedPhantasmItem b) || b.np != NoblePhantasm.GOD_HAND || until == null || now >= until) continue;
            s.shrink(1);
            p.setHealth(p.getMaxHealth());
            var c = p.getBoundingBox().getCenter();
            com.fatemagecraft.vfx.MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 3f, NoblePhantasm.GOD_HAND.color);
            com.fatemagecraft.vfx.MagicFx.glyphs(p.level(), c, 20, 0.8, NoblePhantasm.GOD_HAND.color);
            p.level().playSound(null, p, net.minecraft.sounds.SoundEvents.TOTEM_USE, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.7f);
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.borrowed_god_hand").withStyle(ChatFormatting.GOLD));
            return true;
        }
        return false;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @org.jspecify.annotations.Nullable EquipmentSlot slot) {
        Long until = stack.get(ModDataComponents.BORROWED_UNTIL.get());
        if (until != null && level.getGameTime() < until) return;
        stack.setCount(0);
        if (owner instanceof ServerPlayer p)
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.borrowed_gone", Component.translatable(np.key())).withStyle(ChatFormatting.GRAY));
    }
}
