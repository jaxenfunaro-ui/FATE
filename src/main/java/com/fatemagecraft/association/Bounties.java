package com.fatemagecraft.association;

import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Selling heretics' Magic Crests back to the Association, as freelance Enforcers do (see
 * {@link HereticMagus}). Gap-fill: {@link #PER_TIER} emeralds per tier of each crest.
 */
public final class Bounties {
    private Bounties() {}

    public static final int PER_TIER = 6;

    public static boolean isBounty(ItemStack s) {
        var crest = s.get(ModDataComponents.MAGIC_CREST.get());
        return s.is(ModItems.MAGIC_CREST.get()) && crest != null && HereticMagus.LINEAGE.equals(crest.lineage());
    }

    /** Takes every heretic's crest the magus carries and pays the bounty. Returns the emeralds paid. */
    public static int turnIn(ServerPlayer p) {
        int paid = 0, crests = 0;
        for (ItemStack s : p.getInventory()) {
            if (!isBounty(s)) continue;
            paid += PER_TIER * s.get(ModDataComponents.MAGIC_CREST.get()).tier() * s.getCount();
            crests += s.getCount();
            s.setCount(0);
        }
        if (paid > 0) {
            ItemStack pay = new ItemStack(Items.EMERALD, paid);
            if (!p.getInventory().add(pay)) p.spawnAtLocation(p.level(), pay);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.bounty_paid", crests, paid).withStyle(ChatFormatting.GREEN));
        }
        return paid;
    }
}
