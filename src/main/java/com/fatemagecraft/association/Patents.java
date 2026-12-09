package com.fatemagecraft.association;

import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagicCrest;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Magecraft patents (TYPE-MOON wiki, "Clock Tower"): "magi make a living by obtaining a license from
 * the Department of Policies for every new Magic Formula created, so other people would have to pay
 * to use them"; "Touko Aozaki earns more than £10,000 a month through her many patents". Branch
 * chapters exist partly "to help enforce magecraft copyright".
 *
 * <p>Gap-fills: a formula engraved in one's crest is what can be patented, one holder per formula,
 * for {@link #FEE} emeralds at a clerk; royalties are {@link #PER_DAY} emerald a day per patent (at
 * most {@link #MAX_DAYS} days banked) plus {@link #PER_USE} each time another magus chants it, paid
 * out at the clerk's desk.
 */
public final class Patents {
    private Patents() {}

    public static final int FEE = 5, PER_DAY = 1, PER_USE = 1, MAX_DAYS = 7;
    public static final long DAY = 24000;

    private static ServerLevel overworld(ServerPlayer p) {
        return p.level().getServer().overworld();
    }

    /** Every patent; Touko Aozaki's Touko Travel is hers from the start. */
    public static PatentRegistry registry(ServerPlayer p) {
        var reg = overworld(p).getData(ModAttachments.PATENTS);
        String touko = com.fatemagecraft.witchcraft.BroomFlight.TOUKO_TRAVEL;
        return reg.patents().containsKey(touko) ? reg
                : reg.with(touko, new PatentRegistry.Patent(com.fatemagecraft.witchcraft.BroomFlight.TOUKO, "Touko Aozaki", 0));
    }

    public static List<String> held(ServerPlayer p) {
        UUID id = p.getUUID();
        return registry(p).patents().entrySet().stream().filter(e -> e.getValue().owner().equals(id)).map(Map.Entry::getKey).sorted().toList();
    }

    /** Crest formulae this magus could still patent. */
    public static List<Identifier> patentable(ServerPlayer p) {
        var reg = registry(p).patents();
        return ModAttachments.get(p).crest().map(MagicCrest::storedCrafts).orElse(List.of()).stream()
                .filter(c -> !reg.containsKey(c.toString())).toList();
    }

    public static boolean file(ServerPlayer p, Identifier craft) {
        var reg = registry(p);
        String key = craft.toString();
        Magecraft mc = ModMagecraft.get(craft);
        String fail = !Admission.state(p).member() ? "message.fatemagecraft.enroll_not_member"
                : !Enrollment.nearClerk(p) ? "message.fatemagecraft.enroll_no_clerk"
                : mc == null || !ModAttachments.get(p).crest().map(c -> c.stores(craft)).orElse(false) ? "message.fatemagecraft.patent_not_formula"
                : reg.patents().containsKey(key) ? "message.fatemagecraft.patent_taken"
                : !p.hasInfiniteMaterials() && count(p) < FEE ? "message.fatemagecraft.patent_fee" : null;
        if (fail != null) {
            p.sendSystemMessage(Component.translatable(fail, reg.patents().containsKey(key) ? reg.patents().get(key).name() : "", FEE)
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!p.hasInfiniteMaterials()) pay(p, FEE);
        overworld(p).setData(ModAttachments.PATENTS, reg.with(key, new PatentRegistry.Patent(p.getUUID(), p.getName().getString(), 0)));
        AssociationState s = Admission.state(p);
        if (s.royaltyDay() == 0) p.setData(ModAttachments.ASSOCIATION, s.withRoyaltyDay(day(p)));
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.patent_filed", mc.displayName()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Another magus chanted a patented formula: its holder is owed a royalty. */
    public static void onUse(ServerPlayer user, Identifier craft) {
        var reg = registry(user);
        var patent = reg.patents().get(craft.toString());
        if (patent == null || patent.owner().equals(user.getUUID())) return;
        overworld(user).setData(ModAttachments.PATENTS, reg.with(craft.toString(),
                new PatentRegistry.Patent(patent.owner(), patent.name(), patent.uses() + PER_USE)));
    }

    /** Pays out what the holder is owed. Returns the emeralds paid. */
    public static int collect(ServerPlayer p) {
        List<String> mine = held(p);
        if (mine.isEmpty()) return 0;
        AssociationState s = Admission.state(p);
        long today = day(p);
        long days = Math.min(MAX_DAYS, Math.max(0, today - s.royaltyDay()));
        var reg = registry(p);
        int uses = 0;
        for (String k : mine) {
            var pt = reg.patents().get(k);
            uses += pt.uses();
            if (pt.uses() > 0) reg = reg.with(k, new PatentRegistry.Patent(pt.owner(), pt.name(), 0));
        }
        overworld(p).setData(ModAttachments.PATENTS, reg);
        p.setData(ModAttachments.ASSOCIATION, s.withRoyaltyDay(today));
        int total = (int) (days * PER_DAY * mine.size()) + uses;
        if (total > 0) {
            ItemStack pay = new ItemStack(Items.EMERALD, total);
            if (!p.getInventory().add(pay)) p.spawnAtLocation(p.level(), pay);
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.royalties", total, mine.size()).withStyle(ChatFormatting.GREEN));
        }
        return total;
    }

    /** Links to file each patentable formula, shown at the desk. */
    public static void offer(ServerPlayer p) {
        for (Identifier c : patentable(p)) {
            Magecraft mc = ModMagecraft.get(c);
            if (mc == null) continue;
            p.sendSystemMessage(Component.translatable("message.fatemagecraft.patent_offer", mc.displayName(), FEE)
                    .withStyle(s -> s.withColor(ChatFormatting.YELLOW).withClickEvent(new ClickEvent.RunCommand("/magus patent " + c))));
        }
    }

    static long day(ServerPlayer p) {
        return p.level().getGameTime() / DAY;
    }

    public static int count(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : p.getInventory()) if (s.is(Items.EMERALD)) n += s.getCount();
        return n;
    }

    public static void pay(ServerPlayer p, int amount) {
        for (ItemStack s : p.getInventory()) {
            if (amount <= 0) return;
            if (!s.is(Items.EMERALD)) continue;
            int take = Math.min(amount, s.getCount());
            s.shrink(take);
            amount -= take;
        }
    }
}
