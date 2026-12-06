package com.fatemagecraft.magic;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.association.Admission;
import com.fatemagecraft.association.Enforcer;
import com.fatemagecraft.association.HereticMagus;
import com.fatemagecraft.association.MagusRank;
import com.fatemagecraft.eye.RitualPedestalBlockEntity;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.jewel.GemItem;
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
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The three ways to a True Magic (approved by the user, 2026-12-06; all gap-fill in form):
 * <ul>
 *   <li><b>The Aozaki path, to the Fifth.</b> TYPE-MOON wiki ("Fifth Magic"): the Aozaki head "found a
 *       path to the Swirl of the Root but did not take it himself, wanting a successor to take the path";
 *       Aoko "opened the path" in a magecraft duel with Touko, and the Counter Force struck at her. Here a
 *       magus carrying the Aozaki Testament who defeats a magus (a player, an Enforcer or a heretic
 *       magus) opens it, if no one holds the Fifth.</li>
 *   <li><b>Zelretch's assignment, to the Second.</b> His Treasure Chest, "granted to the Tohsaka
 *       House", holds the Kaleidostick and the Jeweled Sword's blueprints. Carrying the blueprints while
 *       firing Shirou's projected Jeweled Sword for {@value #ASSIGNMENT_PULSES} pulses (about ten
 *       minutes) completes it: the Second, if no one holds it, and the original sword.</li>
 *   <li><b>The Root ritual.</b> Magic is reached at the Swirl of the Root "by a path no one has taken".
 *       A magus of Brand rank or above, sneaking with an Ether Clump on their consecrated ritual circle at
 *       midnight under a full moon, with {@value #GEMS} cut gems and {@value #CLUMPS} Ether Clumps laid on
 *       Ritual Pedestals within {@value #PEDESTAL_RANGE} blocks, is granted a Magic no one holds (the
 *       Third waits for the Holy Grail War). It is the only way to the First and the Fourth.</li>
 * </ul>
 * Opening a path is using the Magic, so the Counter Force answers at once. An Ether Clump can also form
 * when a magus's chant is broken ({@link #CHANT_CLUMP_CHANCE} of the time): "a failed materialization
 * attempt of Ether", "mainly when there is some sort of failure on the part of the magus".
 */
public final class Paths {
    private Paths() {}

    public static final int ASSIGNMENT_PULSES = 4000;
    public static final int GEMS = 64;
    public static final int CLUMPS = 8;
    public static final int PEDESTAL_RANGE = 6;
    public static final float CHANT_CLUMP_CHANCE = 0.25f;
    private static final String ASSIGNMENT = "fatemagecraft:zelretch_assignment";

    private static boolean carries(ServerPlayer p, Item item) {
        for (ItemStack s : p.getInventory()) if (s.is(item)) return true;
        return false;
    }

    private static void take(ServerPlayer p, Item item) {
        for (ItemStack s : p.getInventory()) if (s.is(item)) { s.shrink(1); return; }
    }

    private static void say(ServerPlayer p, String key, ChatFormatting style, Object... args) {
        p.sendSystemMessage(Component.translatable("message.fatemagecraft." + key, args).withStyle(style));
    }

    /** Opens a path: the Magic, the Counter Force's answer and the light of the Root. */
    private static boolean open(ServerPlayer p, TrueMagic m) {
        if (!MagicService.grant(p, m)) return false;
        MagicService.use(p, m, null);
        MagicFx.motes(p.level(), p.position().add(0, 1, 0), 160, 3, 0.1, m.color);
        return true;
    }

    // ---- the Aozaki path ----------------------------------------------------------------------------

    static boolean magus(LivingEntity e) {
        return e instanceof Enforcer || e instanceof HereticMagus
                || e instanceof ServerPlayer sp && ModAttachments.get(sp).isAwakened();
    }

    /** A magus carrying the Testament has defeated another. Public for tests. */
    public static boolean duelWon(ServerPlayer p, LivingEntity loser) {
        if (!magus(loser) || !carries(p, ModItems.AOZAKI_TESTAMENT.get())) return false;
        if (MagicService.magicians(p.level().getServer()).of(TrueMagic.FIFTH).isPresent()) {
            say(p, "path_held", ChatFormatting.GRAY, TrueMagic.FIFTH.title());
            return false;
        }
        if (MagicService.magicOf(p).isPresent()) return false;
        take(p, ModItems.AOZAKI_TESTAMENT.get());
        say(p, "aozaki_path", ChatFormatting.BLUE);
        return open(p, TrueMagic.FIFTH);
    }

    // ---- Zelretch's assignment ------------------------------------------------------------------------

    /** One pulse of the projected Jeweled Sword. Public for tests. */
    public static void assignmentPulse(ServerPlayer p) {
        if (!carries(p, ModItems.JEWELED_SWORD_BLUEPRINTS.get())) return;
        int done = p.getPersistentData().getIntOr(ASSIGNMENT, 0) + 1;
        p.getPersistentData().putInt(ASSIGNMENT, done);
        if (done % (ASSIGNMENT_PULSES / 4) == 0 && done < ASSIGNMENT_PULSES)
            say(p, "assignment_progress", ChatFormatting.LIGHT_PURPLE, done * 100 / ASSIGNMENT_PULSES);
        if (done < ASSIGNMENT_PULSES) return;
        if (MagicService.magicians(p.level().getServer()).of(TrueMagic.SECOND).isPresent() || MagicService.magicOf(p).isPresent()) {
            say(p, "path_held", ChatFormatting.GRAY, TrueMagic.SECOND.title());
            p.getPersistentData().putInt(ASSIGNMENT, ASSIGNMENT_PULSES - 1);   // ready again if the Second comes free
            return;
        }
        p.getPersistentData().remove(ASSIGNMENT);
        take(p, ModItems.JEWELED_SWORD_BLUEPRINTS.get());
        say(p, "assignment_done", ChatFormatting.LIGHT_PURPLE);
        MagicService.grant(p, TrueMagic.SECOND);
        p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.JEWELED_SWORD_KISCHUR.get()), net.minecraft.util.Prediction.SERVER_ONLY);
    }

    // ---- the Root ritual ------------------------------------------------------------------------------

    /** Whether it is midnight under a full moon where {@code p} stands. */
    static boolean fullMoonMidnight(ServerPlayer p) {
        long time = p.level().getOverworldClockTime() % 24000;
        MoonPhase phase = p.level().environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, p.position());
        return phase == MoonPhase.FULL_MOON && time >= 17000 && time <= 19000;
    }

    /** The Root ritual on the circle at {@code circle}. Public for tests; {@code skipSky} ignores moon and hour. */
    public static Optional<TrueMagic> rootRitual(ServerPlayer p, BlockPos circle, boolean skipSky) {
        ServerLevel level = p.level();
        if (!(level.getBlockEntity(circle) instanceof BoundedFieldBlockEntity be) || !be.anchor().ritual || !be.consecrated() || !be.isOwner(p))
            return fail(p, "root_circle");
        if (Admission.state(p).magusRank().ordinal() < MagusRank.BRAND.ordinal()) return fail(p, "root_rank");
        if (!skipSky && !fullMoonMidnight(p)) return fail(p, "root_moon");
        if (MagicService.magicOf(p).isPresent()) return fail(p, "root_already");
        List<RitualPedestalBlockEntity> pedestals = new ArrayList<>();
        int gems = 0, clumps = 0;
        for (BlockPos pos : BlockPos.betweenClosed(circle.offset(-PEDESTAL_RANGE, -2, -PEDESTAL_RANGE), circle.offset(PEDESTAL_RANGE, 2, PEDESTAL_RANGE))) {
            if (!(level.getBlockEntity(pos) instanceof RitualPedestalBlockEntity pe)) continue;
            pedestals.add(pe);
            if (pe.item().getItem() instanceof GemItem) gems += pe.item().getCount();
            if (pe.item().is(ModItems.ETHER_CLUMP.get())) clumps += pe.item().getCount();
        }
        if (gems < GEMS || clumps < CLUMPS) return fail(p, "root_offering");
        List<TrueMagic> free = new ArrayList<>();
        var all = MagicService.magicians(level.getServer());
        for (TrueMagic m : TrueMagic.values()) if (m != TrueMagic.THIRD && all.of(m).isEmpty()) free.add(m);
        if (free.isEmpty()) return fail(p, "root_none");
        // The offering is spent: every gem and clump on the pedestals goes into the path.
        for (RitualPedestalBlockEntity pe : pedestals)
            if (pe.item().getItem() instanceof GemItem || pe.item().is(ModItems.ETHER_CLUMP.get())) pe.setItem(ItemStack.EMPTY);
        TrueMagic m = free.get(level.getRandom().nextInt(free.size()));
        Vec3 c = Vec3.atCenterOf(circle);
        MagicFx.stream(level, MagicFx.mote(0xFFFFFF), c, c.add(0, 40, 0), 2);
        MagicFx.shockwave(level, c, 12f, m.color);
        level.playSound(null, circle, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1f, 1.2f);
        say(p, "root_reached", ChatFormatting.WHITE);
        open(p, m);
        if (m == TrueMagic.FOURTH) say(p, "fourth_sealed", ChatFormatting.DARK_GRAY);
        return Optional.of(m);
    }

    private static Optional<TrueMagic> fail(ServerPlayer p, String key) {
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft." + key).withStyle(ChatFormatting.GRAY));
        return Optional.empty();
    }

    // ---- Ether Clumps from broken chants --------------------------------------------------------------

    /** A broken chant's half-built formula sometimes sets as an Ether Clump. */
    public static void chantBroken(ServerPlayer p) {
        if (p.getRandom().nextFloat() >= CHANT_CLUMP_CHANCE) return;
        p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.ETHER_CLUMP.get()), net.minecraft.util.Prediction.SERVER_ONLY);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.chant_clump").withStyle(ChatFormatting.DARK_PURPLE));
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onDeath(LivingDeathEvent event) {
            if (event.getSource().getEntity() instanceof ServerPlayer p && p != event.getEntity()) duelWon(p, event.getEntity());
        }
    }
}
