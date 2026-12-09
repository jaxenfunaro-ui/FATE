package com.fatemagecraft.grail;

import com.fatemagecraft.eye.RitualPedestalBlockEntity;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Spiritual Evocation: Partial Access (TYPE-MOON wiki "Servant"): magi "perform rituals to borrow their power to
 * mimic Servants, such as using Spiritual Evocation's Partial Access", though "the technique to momentarily
 * borrow a part of such a power is extraordinarily hard to do". Here, with the hand empty and sneaking, a magus
 * works it on a summoning circle: the hero's catalyst on a Ritual Pedestal within {@value #RANGE} blocks, a
 * rite's offerings on the others, circuits open and the rite's magical energy paid. It can fail (more often
 * for poorer circuits), and then the formula turns on the magus; it can succeed, and one Noble Phantasm is the
 * magus's for a while ({@link BorrowedPhantasmItem}). The offerings are spent either way; the catalyst is not.
 * The same circle and gesture with the heavier offerings of {@link TranceMediumship#offerings} work Trance
 * Mediumship instead, the hero itself taken into the magus's body; then the result is the hero's first rite's
 * Noble Phantasm.
 * <p>Gap-fills: all of each rite (its offerings, cost, chance, duration), the backlash.
 */
public final class SpiritualEvocation {
    private SpiritualEvocation() {}

    public static final int RANGE = 4;

    /** One Partial Access rite. */
    public record Rite(NoblePhantasm np, Map<Item, Integer> offerings, float prana, int seconds) {}

    public static List<Rite> rites() {
        return List.of(
                // "sheathed in the breath of the planet, a torrent of shining life": crystallised light
                new Rite(NoblePhantasm.EXCALIBUR, Map.of(Items.DIAMOND, 4, Items.GLOWSTONE_DUST, 4), 150f, 60),
                // the Wind King's barrier: the breeze's own rods
                new Rite(NoblePhantasm.INVISIBLE_AIR, Map.of(Items.BREEZE_ROD, 4), 60f, 180),
                // "I am the bone of my sword": swords for the hill, and fire for its burning sky
                new Rite(NoblePhantasm.UNLIMITED_BLADE_WORKS, Map.of(Items.IRON_SWORD, 4, Items.BLAZE_POWDER, 8), 150f, 60),
                // the spear Scáthach made from the bones of the sea beast Coinchenn: bone and the sea's own shards
                new Rite(NoblePhantasm.GAE_BOLG, Map.of(Items.BONE, 4, Items.PRISMARINE_SHARD, 4), 120f, 60),
                // the golden bridle, and Pegasus called "using her own blood as a catalyst": gold, blood, feathers for the wings
                new Rite(NoblePhantasm.BELLEROPHON, Map.of(Items.GOLD_INGOT, 4, ModItems.BLOOD_VIAL.get(), 1, Items.FEATHER, 4), 160f, 60),
                // "Destroyer of All Talismans", an iridescent jagged dagger: shards for the blade, paper for the talismans it breaks
                new Rite(NoblePhantasm.RULE_BREAKER, Map.of(Items.AMETHYST_SHARD, 4, Items.PAPER, 4), 100f, 60),
                // a technique, not a mystery, so the hardest to borrow: a long blade for the Monohoshi Zao, feathers
                // for the swallow he spent his life trying to cut down; it lasts half a minute
                new Rite(NoblePhantasm.TSUBAME_GAESHI, Map.of(Items.IRON_SWORD, 1, Items.FEATHER, 3), 140f, 30),
                // the Twelve Labours: the Nemean lion's hide (the first) and an apple of the Hesperides (the
                // eleventh); one life of his twelve, held for five minutes
                new Rite(NoblePhantasm.GOD_HAND, Map.of(Items.LEATHER, 4, Items.GOLDEN_APPLE, 1), 160f, 300),
                // the false Avesta, "the sacred texts" written over him: paper and ink for its scripture, a bone for
                // the sacrifice; borrowed, it is released once (the magus's own wounds sent back)
                new Rite(NoblePhantasm.VERG_AVESTA, Map.of(Items.PAPER, 4, Items.INK_SAC, 2, Items.BONE, 1), 60f, 120),
                // Excalibur Morgan: Excalibur's own rite, blackened; Avalon still the catalyst (it is Artoria's), with
                // the Grail's curse in the wither rose and coal for the black
                new Rite(NoblePhantasm.EXCALIBUR_MORGAN, Map.of(Items.DIAMOND, 4, Items.WITHER_ROSE, 1, Items.COAL, 4), 150f, 60),
                // Avalon, released: the sheath's gold and blue, and the fairies' own glimmer that made it (step 16);
                // the catalyst is Avalon itself, kept, and the borrowed Utopia stands once round the magus
                new Rite(NoblePhantasm.AVALON, Map.of(Items.GOLD_INGOT, 4, Items.LAPIS_LAZULI, 4, Items.GLOW_BERRIES, 2), 180f, 60));
    }

    /** The hero whose catalyst draws {@code np}: Saber Alter's is Artoria's (Avalon), there being none of her own. */
    static ServantKind owner(NoblePhantasm np) { return np.owner == ServantKind.ARTORIA_ALTER ? ServantKind.ARTORIA : np.owner; }

    /** Chance the rite takes, from circuit quality [gap-fill]. */
    public static float chance(MagusData d) {
        return Math.clamp(0.2f + 0.4f * d.circuitQuality(), 0.1f, 0.9f);
    }

    /** The rite on the circle at {@code circle}; {@code roll} in [0,1) decides success. Public for tests. */
    public static Optional<NoblePhantasm> perform(ServerPlayer p, BlockPos circle, float roll) {
        MagusData d = ModAttachments.get(p);
        if (!d.isAwakened() || !d.circuitsActive()) return fail(p, "summon_circuits");
        ServerLevel level = p.level();
        List<RitualPedestalBlockEntity> pedestals = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(circle.offset(-RANGE, -1, -RANGE), circle.offset(RANGE, 1, RANGE)))
            if (level.getBlockEntity(pos) instanceof RitualPedestalBlockEntity pe && !pe.item().isEmpty()) pedestals.add(pe);
        ServantKind hero = null;
        RitualPedestalBlockEntity catalystOn = null;
        for (RitualPedestalBlockEntity pe : pedestals) {
            Optional<ServantKind> k = Summoning.catalyst(pe.item());
            if (k.isPresent()) { hero = k.get(); catalystOn = pe; break; }
        }
        if (hero == null) return fail(p, "evocation_catalyst");
        Map<Item, Integer> laid = new HashMap<>();
        for (RitualPedestalBlockEntity pe : pedestals) if (pe != catalystOn) laid.merge(pe.item().getItem(), pe.item().getCount(), Integer::sum);
        Rite rite = null;
        for (Rite r : rites()) if (owner(r.np()) == hero && r.offerings().equals(laid)) rite = r;
        if (rite == null && TranceMediumship.offerings(hero).equals(laid)) {   // the heavier rite: the hero itself
            List<RitualPedestalBlockEntity> offered = new ArrayList<>(pedestals);
            offered.remove(catalystOn);
            return TranceMediumship.perform(p, circle, hero, offered, roll) ? Optional.of(TranceMediumship.base(hero).np()) : Optional.empty();
        }
        if (rite == null) return fail(p, "evocation_offering");
        if (!Servants.pay(p, rite.prana())) return fail(p, "evocation_energy");
        for (RitualPedestalBlockEntity pe : pedestals) if (pe != catalystOn) pe.setItem(ItemStack.EMPTY);
        Vec3 c = Vec3.atBottomCenterOf(circle);
        if (roll >= chance(d)) {   // the formula turns on the magus
            d.setCircuitHeat(d.circuitHeat() + 40f);
            p.hurtServer(level, level.damageSources().magic(), 6f);
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
            MagicFx.shards(level, c.add(0, 0.5, 0), 40, 0.4, 0x8A2030);
            level.playSound(null, circle, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
            return fail(p, "evocation_failed");
        }
        NoblePhantasm done = rite.np();
        ItemStack borrowed = new ItemStack(switch (rite.np()) {
            case EXCALIBUR -> ModItems.BORROWED_EXCALIBUR.get();
            case UNLIMITED_BLADE_WORKS -> ModItems.BORROWED_UNLIMITED_BLADE_WORKS.get();
            case GAE_BOLG -> ModItems.BORROWED_GAE_BOLG.get();
            case BELLEROPHON -> ModItems.BORROWED_BELLEROPHON.get();
            case RULE_BREAKER -> ModItems.BORROWED_RULE_BREAKER.get();
            case TSUBAME_GAESHI -> ModItems.BORROWED_MONOHOSHI_ZAO.get();
            case GOD_HAND -> ModItems.BORROWED_GOD_HAND.get();
            case EXCALIBUR_MORGAN -> ModItems.BORROWED_EXCALIBUR_MORGAN.get();
            case VERG_AVESTA -> ModItems.BORROWED_VERG_AVESTA.get();
            case AVALON -> ModItems.BORROWED_AVALON.get();
            default -> ModItems.BORROWED_INVISIBLE_AIR.get();
        });
        borrowed.set(ModDataComponents.BORROWED_UNTIL.get(), level.getGameTime() + rite.seconds() * 20L);
        p.getInventory().placeItemBackInInventory(borrowed, net.minecraft.util.Prediction.SERVER_ONLY);
        MagicFx.glyphs(level, c.add(0, 0.5, 0), 50, 1.3, rite.np().color);
        MagicFx.stream(level, MagicFx.mote(rite.np().color), c.add(0, 4, 0), p.getEyePosition(), 3);
        level.playSound(null, circle, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.5f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.evocation_done", Component.translatable(rite.np().key()), rite.seconds())
                .withStyle(s -> s.withColor(done.color)));
        return Optional.of(rite.np());
    }

    private static Optional<NoblePhantasm> fail(ServerPlayer p, String key) {
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft." + key).withStyle(ChatFormatting.GRAY));
        return Optional.empty();
    }
}
