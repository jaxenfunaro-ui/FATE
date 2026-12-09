package com.fatemagecraft.grail;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Command Spells (令呪), TYPE-MOON wiki "Command Spell":
 * <ul>
 *   <li>"Masters obtain three Command Spells", seals usually "on the back of the right hand", each of
 *       "three parts to it, strokes, that fade upon usage"; "the Fuyuki Holy Grail grants a total of
 *       twenty-one ... in each war".</li>
 *   <li>A Master who loses the right to be one loses them, and "lost Command Spells are reclaimed by the
 *       Holy Grail"; those "left after the Holy Grail War ... are amassed in the hands of the supervisor"
 *       ({@link GrailSpells}).</li>
 *   <li>"If the Master or Servant are in critical danger, it may throb to warn them" (the HUD).</li>
 *   <li>Spent with no Servant to order, a Command Spell is a vast store of magical energy: Rin and Kirei
 *       burn theirs as one.</li>
 * </ul>
 * Orders to a Servant ({@link Servants#order}): come to me (it is beside the Master at once), be
 * strengthened, stand down. Gap-fills: the Command Spell key and screen, what one Command Spell's energy
 * refills, each order's effect, death costing the seals.
 */
public final class CommandSpells {
    private CommandSpells() {}

    public static final int MAX = 3;
    public static final int PER_WAR = 21;
    public static final int SEAL = 0xD81E2E;

    /** What a Command Spell is spent on: an order to the Servant, or its store of magical energy. */
    public enum Order { COME, STRENGTHEN, STAND_DOWN, PRANA, FALSE_ATTENDANT, CUT_WORMS }

    public static int strokes(net.minecraft.world.entity.player.Player p) { return p.getData(ModAttachments.COMMAND_SPELLS); }

    private static void set(ServerPlayer p, int n) { p.setData(ModAttachments.COMMAND_SPELLS, Math.clamp(n, 0, MAX)); }

    public static GrailSpells pool(ServerPlayer p) { return p.level().getServer().overworld().getData(ModAttachments.GRAIL_SPELLS); }

    private static void setPool(ServerPlayer p, GrailSpells g) { p.level().getServer().overworld().setData(ModAttachments.GRAIL_SPELLS, g); }

    /** Where the seals sit: the back of the right hand (the main hand, here). */
    static Vec3 hand(ServerPlayer p) {
        float side = p.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;
        double yaw = Math.toRadians(p.getYRot());
        return p.position().add(Math.cos(yaw) * 0.35 * side, 0.9, Math.sin(yaw) * 0.35 * side);
    }

    /** The Grail chooses {@code p}: three Command Spells appear (topped up to three). Public for the War. */
    public static void grant(ServerPlayer p) {
        if (strokes(p) >= MAX) return;
        set(p, MAX);
        MagicFx.glyphs(p.level(), hand(p), 14, 0.15, SEAL);
        p.level().playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.8f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.command_spells_granted").withStyle(ChatFormatting.DARK_RED));
    }

    /** One stroke fades for {@code order}; false if none is left. */
    public static boolean spend(ServerPlayer p, Order order) {
        int left = strokes(p);
        if (left <= 0) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.command_spells_none").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (order != Order.PRANA && order != Order.CUT_WORMS && !Servants.bond(p).bound()) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.servant_none").withStyle(ChatFormatting.GRAY));
            return false;
        }
        ItemStack book = ItemStack.EMPTY;
        if (order == Order.FALSE_ATTENDANT && (book = FalseAttendantBook.make(p)).isEmpty()) {   // checked before the seal fades
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.false_attendant_needs").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (order == Order.CUT_WORMS && !wormsToCut(p)) {
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.cut_worms_none").withStyle(ChatFormatting.GRAY));
            return false;
        }
        set(p, left - 1);
        ServerLevel level = p.level();
        MagicFx.shockwave(level, hand(p), 1.4f, SEAL);
        MagicFx.sparks(level, hand(p), 24, 0.1, 0.1, 0.1, SEAL);
        level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.5f);
        switch (order) {
            case COME, STRENGTHEN, STAND_DOWN -> {
                Servants.order(p, order);
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.command_spell_" + order.name().toLowerCase(java.util.Locale.ROOT), left - 1)
                        .withStyle(ChatFormatting.DARK_RED));
            }
            case FALSE_ATTENDANT -> {   // the right to command, written into a book with a Crest Worm
                p.getInventory().placeItemBackInInventory(book, net.minecraft.util.Prediction.SERVER_ONLY);
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.command_spell_false_attendant", left - 1).withStyle(ChatFormatting.DARK_RED));
            }
            case CUT_WORMS -> {   // canon: Kariya's implanted worms cut off by Command Spells; and a Servant's
                if (Servants.bond(p).bound()) Servants.order(p, order);
                com.fatemagecraft.matou.Matou.burnOut(p);
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.command_spell_cut_worms", left - 1).withStyle(ChatFormatting.DARK_RED));
            }
            case PRANA -> {   // the seal's whole store of magical energy, burnt at once
                MagusData d = ModAttachments.get(p);
                d.setOd(d.odMax());
                d.setMana(d.manaCapacity());
                d.setCircuitHeat(0);
                p.sendOverlayMessage(Component.translatable("message.fatemagecraft.command_spell_prana", left - 1).withStyle(ChatFormatting.DARK_RED));
            }
        }
        return true;
    }

    /** Whether {@code p} carries implanted worms beyond the nerves, or their Servant is bound by one. */
    static boolean wormsToCut(ServerPlayer p) {
        var s = com.fatemagecraft.matou.Matou.state(p);
        ServantEntity e = Servants.body(p);
        return s.crestWorms() > s.nerveWorms() || e != null && com.fatemagecraft.matou.Puppets.of(e).bound();
    }

    /** Rule Breaker: {@code from}'s seals pass to {@code to}, as many as fit; the rest go back to the Grail with the contract. */
    static void seize(ServerPlayer from, ServerPlayer to) {
        int moved = Math.min(strokes(from), MAX - strokes(to));
        if (moved <= 0) return;
        set(from, strokes(from) - moved);
        set(to, strokes(to) + moved);
        MagicFx.glyphs(to.level(), hand(to), 14, 0.15, SEAL);
    }

    /** {@code p} is no Master any more: the seals go back to the Grail. Public for tests. */
    public static void lose(ServerPlayer p) {
        int left = strokes(p);
        if (left <= 0) return;
        set(p, 0);
        setPool(p, pool(p).withReclaimed(pool(p).reclaimed() + left));
    }

    /** {@code n} seals of a Master who is no player (an {@link NpcMaster}) go back to the Grail. */
    public static void reclaim(ServerLevel level, int n) {
        if (n <= 0) return;
        ServerLevel o = level.getServer().overworld();
        GrailSpells g = o.getData(ModAttachments.GRAIL_SPELLS);
        o.setData(ModAttachments.GRAIL_SPELLS, g.withReclaimed(g.reclaimed() + n));
    }

    /** The War is over: whatever the Grail took back passes to the Overseer. Public for the War. */
    public static void toOverseer(ServerPlayer anyone) { toOverseer(anyone.level()); }

    public static void toOverseer(ServerLevel level) {
        ServerLevel o = level.getServer().overworld();
        GrailSpells g = o.getData(ModAttachments.GRAIL_SPELLS);
        o.setData(ModAttachments.GRAIL_SPELLS, new GrailSpells(0, g.overseer() + g.reclaimed()));
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        /** A Master who dies loses the right to be one. */
        @SubscribeEvent
        public static void onClone(PlayerEvent.Clone event) {
            if (event.isWasDeath() && event.getOriginal() instanceof ServerPlayer dead) lose(dead);
        }
    }
}
