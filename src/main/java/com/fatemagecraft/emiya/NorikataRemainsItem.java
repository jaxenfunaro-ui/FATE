package com.fatemagecraft.emiya;

import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.energy.PranaService;
import com.fatemagecraft.mysticcode.MysticCodeItem;
import com.fatemagecraft.mysticcode.MysticCodeState;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Norikata Emiya's Sealing-Designated remains. TYPE-MOON wiki ("Norikata Emiya", "Doctor
 * Heartless"): the Association kept his body; "To use the Emiya magecraft, Heartless steals
 * Noritaka's Sealing-designated remains, consisting of his brain, eyes, nervous system, and Magic
 * Circuits in a jar."
 *
 * <p>Whoever holds the jar works Innate Time Control through Norikata's own circuits, without
 * knowing it: use raises the selected degree (Double, Triple, Square Accel, Triple Stagnate) at a
 * Single-Action's Mystery, paying its prana; sneak-use picks the degree; use while altered is
 * Release alter. The World's correction still lands on the holder's body.
 * Gap-fills: that anyone holding it can do this, and how. Left out: Heartless's use of it to
 * accelerate Faker's time into a Divine Spirit (a Servant, with the Holy Grail War).
 */
public class NorikataRemainsItem extends Item {
    public NorikataRemainsItem(Properties p) {
        super(p.component(ModDataComponents.MYSTIC_CODE.get(), MysticCodeState.EMPTY));
    }

    public static TimeAlter degree(ItemStack jar) {
        return (TimeAlter) TimeAlter.all().get(Math.floorMod(MysticCodeItem.state(jar).mode(), TimeAlter.all().size()));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack jar = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            MysticCodeState s = MysticCodeItem.state(jar);
            jar.set(ModDataComponents.MYSTIC_CODE.get(), s.withMode(s.mode() + 1));
            sp.sendOverlayMessage(degree(jar).displayName().copy().withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS_SERVER;
        }
        return work(sp, jar) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** Raises (or releases) the jar's degree through Norikata's circuits. Public for tests. */
    public static boolean work(ServerPlayer p, ItemStack jar) {
        if (TimeAlter.altered(p)) { TimeAlter.release(p); return true; }
        MagusData d = ModAttachments.get(p);
        TimeAlter craft = degree(jar);
        float cost = craft.castCost(new CastContext.Preview(p, d, AriaTier.SINGLE_ACTION));
        if (!PranaService.channel(p, d, cost, null).success()) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.norikata_no_prana").withStyle(ChatFormatting.GRAY));
            return false;
        }
        TimeAlter.alter(p, craft.accel(), CastContext.mystery(d, AriaTier.SINGLE_ACTION));
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.time_alter", craft.displayName()).withStyle(ChatFormatting.GOLD));
        return true;
    }
}
