package com.fatemagecraft.magus;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.EyeRitual;
import com.fatemagecraft.eye.RitualPedestalBlockEntity;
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
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The ritual that gives a magus an Origin or an Element.
 *
 * <p>Canon has no such rite: an Origin is fixed at birth and can only be awakened (Araya Souren
 * awakens other people's Origins), and an Element is inborn. This whole ritual is a gap-fill the
 * user chose for Phase 9, built on the same Ritual Circle and four Ritual Pedestals as the eye
 * ritual: stand in the circle with circuits open, the Azoth Dagger in hand, and four reagents
 * that all name the same Origin or Element; stay for {@value #SECONDS} seconds. An Origin
 * replaces the old one. An Element is added, or (sneaking when the rite begins) replaces the
 * whole alignment. Rewriting the soul leaves the magus weak and sick for a while.
 */
@EventBusSubscriber(modid = FateMagecraft.MOD_ID)
public final class OriginRitual {
    private OriginRitual() {}

    public static final int SECONDS = 20;
    public static final int AFTERMATH_TICKS = 1200;
    public static final int ORIGIN_COLOR = 0xF2E2B8;

    /** What a set of reagents asks for: an Origin, or an Element. Exactly one is non-null. */
    public record Target(@Nullable Origin origin, @Nullable Element element, Predicate<ItemStack> reagent) {
        /** Neither an Origin nor an Element: the rite by which a magus makes a Dead Apostle of themself (Phase 10). */
        public boolean vampirism() { return origin == null && element == null; }
        public int color() { return vampirism() ? 0x8A0F1E : element != null ? element.color() : ORIGIN_COLOR; }
        public Component name() {
            if (vampirism()) return com.fatemagecraft.vampire.Vampirism.rankName(com.fatemagecraft.vampire.Vampirism.DEAD_APOSTLE);
            return Component.translatable(element != null ? element.translationKey() : origin.translationKey());
        }
    }

    private static Target origin(Origin o, Predicate<ItemStack> r) { return new Target(o, null, r); }
    private static Target element(Element e, Predicate<ItemStack> r) { return new Target(null, e, r); }

    public static final Target VAMPIRISM = new Target(null, null, s -> s.is(ModItems.BLACK_BLOOD.get()));

    /** The reagents (gap-fills): each Element by its jewel or a thing of its nature, each Origin by its concept. */
    public static final List<Target> TARGETS = List.of(
            element(Element.FIRE, s -> s.is(ModItems.RUBY.get()) || s.is(Items.BLAZE_POWDER)),
            element(Element.WATER, s -> s.is(ModItems.SAPPHIRE.get()) || s.is(Items.PRISMARINE_CRYSTALS)),
            element(Element.EARTH, s -> s.is(ModItems.TOPAZ.get()) || s.is(Items.CLAY_BALL)),
            element(Element.WIND, s -> s.is(Items.FEATHER) || s.is(Items.BREEZE_ROD)),
            element(Element.ETHER, s -> s.is(ModItems.CUT_AMETHYST.get()) || s.is(Items.ENDER_PEARL)),
            element(Element.SWORD, s -> s.is(Items.IRON_INGOT)),
            element(Element.HOLLOW, s -> s.is(Items.ECHO_SHARD)),
            origin(Origin.SWORD, s -> s.is(ItemTags.SWORDS)),
            origin(Origin.SEVERING_AND_BINDING, s -> s.is(Items.SHEARS) || s.is(Items.STRING)),
            origin(Origin.CONSUMPTION, s -> s.is(Items.ROTTEN_FLESH) || s.is(Items.BONE)),
            origin(Origin.STAGNATION, s -> s.is(Items.PACKED_ICE) || s.is(Items.CLOCK)),
            origin(Origin.NOTHINGNESS, s -> s.is(Items.GLASS_BOTTLE)),
            origin(Origin.PROHIBITION, s -> s.is(Items.IRON_BARS) || s.is(Items.IRON_CHAIN)),
            // Phase 10 (gap-fill): four vials of a Dead Apostle's black blood, as Nrvnqsr Chaos turned himself by magecraft.
            VAMPIRISM);

    private record Rite(BlockPos circle, Target target, boolean replace, int ticks) {}

    private static final Map<UUID, Rite> RITES = new ConcurrentHashMap<>();

    /** The one target all four pedestals agree on, or null when one is empty or they disagree. */
    public static @Nullable Target target(Level level, BlockPos circle) {
        Target found = null;
        for (BlockPos p : EyeRitual.pedestals(circle)) {
            if (!(level.getBlockEntity(p) instanceof RitualPedestalBlockEntity be) || be.item().isEmpty()) return null;
            Target t = TARGETS.stream().filter(x -> x.reagent().test(be.item())).findFirst().orElse(null);
            if (t == null || (found != null && t != found)) return null;
            found = t;
        }
        return found;
    }

    /** Starts the rite (Azoth Dagger use). Returns false, with a reason shown, when it cannot. */
    public static boolean begin(ServerPlayer p) {
        BlockPos circle = EyeRitual.circleUnder(p);
        if (circle == null) return false;
        MagusData d = ModAttachments.get(p);
        if (!d.circuitsActive()) return fail(p, "message.fatemagecraft.circuits_closed");
        Target t = target(p.level(), circle);
        if (t == null) return fail(p, "message.fatemagecraft.origin_ritual_reagents");
        boolean replace = t.element() != null && p.isShiftKeyDown();
        if (t.vampirism() ? com.fatemagecraft.vampire.Vampirism.isVampire(p)
                : t.origin() == d.origin() || (t.element() != null && !replace && d.elements().contains(t.element())))
            return fail(p, "message.fatemagecraft.origin_ritual_already", t.name());
        RITES.put(p.getUUID(), new Rite(circle, t, replace, 0));
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.origin_ritual_begin", t.name(), SECONDS)
                .withStyle(ChatFormatting.GOLD));
        p.level().playSound(null, circle, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 0.7f);
        return true;
    }

    public static boolean inProgress(Player p) {
        return RITES.containsKey(p.getUUID());
    }

    public static void tick(ServerPlayer p) {
        Rite r = RITES.get(p.getUUID());
        if (r == null) return;
        ServerLevel level = p.level();
        if (!r.circle().equals(EyeRitual.circleUnder(p)) || !(p.getMainHandItem().getItem() instanceof com.fatemagecraft.mysticcode.AzothDaggerItem)
                || !ModAttachments.get(p).circuitsActive() || target(level, r.circle()) != r.target()) {
            RITES.remove(p.getUUID());
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.eye_ritual_broken").withStyle(ChatFormatting.RED));
            return;
        }
        int ticks = r.ticks() + 1;
        int color = r.target().color();
        if (ticks % 10 == 0) {
            for (BlockPos ped : EyeRitual.pedestals(r.circle()))
                MagicFx.stream(level, MagicFx.mote(color), Vec3.atCenterOf(ped).add(0, 0.6, 0), p.getEyePosition(), 3);
            MagicFx.motes(level, Vec3.atBottomCenterOf(r.circle()).add(0, 0.1, 0), 10, 1.4, 0.03, color);
        }
        if (ticks % 40 == 0) MagicFx.glyphs(level, p.position().add(0, 1, 0), 4, 0.8, color);
        if (ticks < SECONDS * 20) {
            RITES.put(p.getUUID(), new Rite(r.circle(), r.target(), r.replace(), ticks));
            return;
        }
        RITES.remove(p.getUUID());
        for (BlockPos ped : EyeRitual.pedestals(r.circle()))
            if (level.getBlockEntity(ped) instanceof RitualPedestalBlockEntity be) be.setItem(ItemStack.EMPTY);
        complete(p, r.target(), r.replace());
        MagicFx.shockwave(level, Vec3.atBottomCenterOf(r.circle()).add(0, 0.2, 0), 4f, color);
    }

    /** Writes the new Origin or Element into the magus, and leaves them spent. */
    public static void complete(ServerPlayer p, Target t, boolean replace) {
        MagusData d = ModAttachments.get(p);
        if (t.vampirism()) {
            com.fatemagecraft.vampire.Vampirism.turn(p, com.fatemagecraft.vampire.Vampirism.DEAD_APOSTLE, null);
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0, false, false, true));
            p.level().playSound(null, p, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 0.6f);
            return;
        }
        if (t.origin() != null) d.setOrigin(t.origin());
        else if (replace) d.setElements(EnumSet.of(t.element()));
        else d.addElement(t.element());
        com.fatemagecraft.magus.MagusAwakening.grantStarterCrafts(d);   // the new element's or Origin's craft, now, not at next login
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, AFTERMATH_TICKS, 1, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0, false, false, true));
        p.level().playSound(null, p, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.6f);
        String key = t.origin() != null ? "message.fatemagecraft.origin_ritual_origin"
                : replace ? "message.fatemagecraft.origin_ritual_element_replaced" : "message.fatemagecraft.origin_ritual_element_added";
        p.sendSystemMessage(Component.translatable(key, t.name()).withStyle(ChatFormatting.GOLD));
    }

    private static boolean fail(ServerPlayer p, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY));
        return false;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) tick(p);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        RITES.remove(event.getEntity().getUUID());
    }
}
