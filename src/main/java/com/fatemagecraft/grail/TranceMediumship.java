package com.fatemagecraft.grail;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.RitualPedestalBlockEntity;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Trance Mediumship (TYPE-MOON wiki "Servant": magi "perform rituals to borrow their power to mimic Servants,
 * such as using Spiritual Evocation's Partial Access and Trance Mediumship", the technique "extraordinarily
 * hard"). Partial Access borrows one Noble Phantasm ({@link SpiritualEvocation}); here the magus takes the hero
 * itself into their own body for a while: its parameters, its Magic Resistance, its Noble Phantasm (released
 * from the orders screen, the magus paying) and, where it has one, its move in a fight. Worked on the
 * summoning circle as Partial Access is (sneaking, empty-handed), the hero's catalyst on a pedestal, but with
 * the heavier offerings of {@link #offerings}. Canon gives no more than the name; all else is gap-fill.
 * <p>Gap-fills: the offerings (the hero's first Partial Access rite twice over, and three vials of the magus's
 * own blood, the body offered as the vessel); the cost (twice that rite's); the requirements, at least
 * {@value #MIN_CIRCUITS} circuits of quality {@value #MIN_QUALITY} or better (after a Pseudo-Servant's host,
 * chosen for "Magic Circuit quality and talent"); the chance; {@value #SECONDS} s; the parameters' scale
 * ({@link #apply}); one Noble Phantasm release a trance (Tsubame Gaeshi, a technique, every 8 s); Heracles's
 * God Hand as one life that ends the trance; the moves (Strike Air, Gáe Bolg's thrust, Breaker Gorgon) on a
 * melee blow, every 3 s; the failure's backlash; the strain at the end (heat and weakness: the body is not made
 * to hold a Heroic Spirit); ending on death, logout and a change of dimension. Not a Pseudo-Servant (the hero
 * does not take over) and nothing is installed: it is a rite, and it passes.
 */
public final class TranceMediumship {
    private TranceMediumship() {}

    public static final int MIN_CIRCUITS = 50, SECONDS = 60, BLOOD = 3;
    public static final float MIN_QUALITY = 1.5f;
    public static final float FAIL_HEAT = 120f, FAIL_DAMAGE = 12f, END_HEAT = 90f, END_DAMAGE = 4f;
    public static final int MOVE_TICKS = 3 * 20, TECHNIQUE_TICKS = 8 * 20, STRAIN_TICKS = 60 * 20;
    private static final Identifier MODIFIER = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "trance_mediumship");

    /** The hero dwelling in a magus, until when, and when its Noble Phantasm and move come again. */
    public record State(@Nullable ServantKind hero, long until, long npReady, long moveReady) {
        public static final State NONE = new State(null, 0, 0, 0);
    }

    /** The hero's Partial Access rite this one builds on: its first. */
    static SpiritualEvocation.Rite base(ServantKind hero) {
        for (SpiritualEvocation.Rite r : SpiritualEvocation.rites()) if (r.np().owner == hero) return r;
        throw new IllegalArgumentException(hero.id());
    }

    /** The offerings: the base rite's twice over, and the magus's blood. */
    public static Map<Item, Integer> offerings(ServantKind hero) {
        Map<Item, Integer> m = new HashMap<>();
        base(hero).offerings().forEach((i, n) -> m.put(i, 2 * n));
        m.merge(ModItems.BLOOD_VIAL.get(), BLOOD, Integer::sum);
        return m;
    }

    public static float cost(ServantKind hero) { return 2 * base(hero).prana(); }

    /** Chance the rite takes: none of it below quality 1, at most 60% [gap-fill]. */
    public static float chance(MagusData d) {
        return Math.clamp(0.4f * (d.circuitQuality() - 1f), 0.05f, 0.6f);
    }

    public static State state(ServerPlayer p) { return p.getData(ModAttachments.TRANCE); }

    /** The hero dwelling in {@code p}, or null. */
    public static @Nullable ServantKind hero(ServerPlayer p) { return state(p).hero(); }

    /** The rite, its offerings already matched by {@link SpiritualEvocation#perform}; true if the hero comes. */
    static boolean perform(ServerPlayer p, BlockPos circle, ServantKind hero, List<RitualPedestalBlockEntity> offered, float roll) {
        MagusData d = ModAttachments.get(p);
        if (hero(p) != null) return fail(p, "trance_already");
        if (d.circuitQuantity() < MIN_CIRCUITS || d.circuitQuality() < MIN_QUALITY) return fail(p, "trance_vessel");
        if (!Servants.pay(p, cost(hero))) return fail(p, "evocation_energy");
        offered.forEach(pe -> pe.setItem(ItemStack.EMPTY));
        ServerLevel level = p.level();
        Vec3 c = Vec3.atBottomCenterOf(circle);
        if (roll >= chance(d)) {   // the hero will not be held: worse than a Partial Access gone wrong
            d.setCircuitHeat(d.circuitHeat() + FAIL_HEAT);
            p.hurtServer(level, level.damageSources().magic(), FAIL_DAMAGE);
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 300, 0));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STRAIN_TICKS, 1));
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 1));
            MagicFx.shards(level, c.add(0, 0.5, 0), 70, 0.6, 0x8A2030);
            MagicFx.shockwave(level, c.add(0, 0.1, 0), 4f, 0x8A2030);
            level.playSound(null, circle, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2f, 0.5f);
            return fail(p, "trance_failed");
        }
        long now = level.getGameTime();
        p.setData(ModAttachments.TRANCE, new State(hero, now + SECONDS * 20L, now, now));
        apply(p, hero);
        p.setHealth(p.getMaxHealth());
        MagicFx.shockwave(level, c.add(0, 0.1, 0), 4f, hero.color);
        MagicFx.glyphs(level, c.add(0, 0.5, 0), 80, 1.5, hero.color);
        MagicFx.stream(level, MagicFx.mote(hero.color), c.add(0, 6, 0), p.getBoundingBox().getCenter(), 4);
        level.playSound(null, circle, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 0.6f);
        level.playSound(null, circle, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.7f, 1.2f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.trance_done", Component.translatable(hero.servantClass.key()), SECONDS)
                .withStyle(s -> s.withColor(hero.color)));
        return true;
    }

    /** The hero's parameters on the magus: Strength to blows, Endurance to health and armour, Agility to speed. */
    static void apply(ServerPlayer p, ServantKind hero) {
        set(p, Attributes.ATTACK_DAMAGE, 1.5 * hero.strength.value(), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MAX_HEALTH, 4 * hero.endurance.value(), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ARMOR, hero.armor(), AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_SPEED, 0.06 * hero.agility.value(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void set(ServerPlayer p, Holder<Attribute> a, double v, AttributeModifier.Operation op) {
        var inst = p.getAttribute(a);
        if (inst == null) return;
        inst.removeModifier(MODIFIER);
        if (v != 0) inst.addTransientModifier(new AttributeModifier(MODIFIER, v, op));
    }

    /** The hero leaves; with {@code strain}, the body pays for having held it. */
    public static void end(ServerPlayer p, boolean strain) {
        ServantKind hero = hero(p);
        if (hero == null) return;
        p.setData(ModAttachments.TRANCE, State.NONE);
        for (var a : List.of(Attributes.ATTACK_DAMAGE, Attributes.MAX_HEALTH, Attributes.ARMOR, Attributes.MOVEMENT_SPEED)) set(p, a, 0, null);
        p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
        if (!strain) return;
        MagusData d = ModAttachments.get(p);
        d.setCircuitHeat(d.circuitHeat() + END_HEAT);
        p.hurtServer(p.level(), p.level().damageSources().magic(), END_DAMAGE);
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STRAIN_TICKS, 1));
        p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, STRAIN_TICKS, 1));
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STRAIN_TICKS / 2, 0));
        MagicFx.shards(p.level(), p.getBoundingBox().getCenter(), 30, 0.3, hero.color);
        p.level().playSound(null, p, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, 0.8f);
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft.trance_ended").withStyle(ChatFormatting.RED));
    }

    /** The orders screen's release, for a magus with a hero within: its Noble Phantasm from the magus's own hand. Public for tests. */
    public static boolean release(ServerPlayer p) {
        State s = state(p);
        ServantKind hero = s.hero();
        if (hero == null) return false;
        NoblePhantasm np = NoblePhantasm.primary(hero);
        if (np == null) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.trance_god_hand").withStyle(ChatFormatting.GOLD)); return false; }
        long now = p.level().getGameTime();
        if (now < s.npReady()) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_recovering").withStyle(ChatFormatting.GRAY)); return false; }
        if (!Servants.pay(p, np.cost)) { p.sendOverlayMessage(Component.translatable("message.fatemagecraft.np_energy").withStyle(ChatFormatting.RED)); return false; }
        // a technique comes again; a true Noble Phantasm only once a trance
        p.setData(ModAttachments.TRANCE, new State(hero, s.until(), np.spentOnRelease() ? s.until() : now + TECHNIQUE_TICKS, s.moveReady()));
        np.release(p, p.getLookAngle(), Servants.side(p));
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.np_released", Component.translatable(np.key())).withStyle(st -> st.withColor(np.color)));
        return true;
    }

    /** The hero's own move in a fight, on a melee blow, or null. */
    static @Nullable NoblePhantasm move(ServantKind hero) {
        return switch (hero) {
            case ARTORIA -> NoblePhantasm.INVISIBLE_AIR;
            case CU_CHULAINN -> NoblePhantasm.GAE_BOLG;
            case MEDUSA -> NoblePhantasm.BREAKER_GORGON;
            default -> null;
        };
    }

    /** A melee blow by a magus with a hero within: the hero's move follows it, the magus paying. Public for tests. */
    public static void strike(ServerPlayer p, net.minecraft.world.entity.LivingEntity foe) {
        State s = state(p);
        NoblePhantasm move = s.hero() == null ? null : move(s.hero());
        long now = p.level().getGameTime();
        if (move == null || now < s.moveReady()) return;
        p.setData(ModAttachments.TRANCE, new State(s.hero(), s.until(), s.npReady(), now + MOVE_TICKS));   // first, so the move's own blow does not call it again
        if (!Servants.pay(p, move.cost)) return;
        move.release(p, foe.getBoundingBox().getCenter().subtract(p.getEyePosition()), Servants.side(p));
    }

    /** Each second: the hero's aura, the last ten seconds' warning, and its leaving. Public for tests. */
    public static void tick(ServerPlayer p) {
        State s = state(p);
        if (s.hero() == null) return;
        long left = s.until() - p.level().getGameTime();
        if (left <= 0) { end(p, true); return; }
        MagicFx.glyphs(p.level(), p.getBoundingBox().getCenter(), 6, 0.6, s.hero().color);
        if (left <= 200 && left > 180)
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.trance_fading").withStyle(ChatFormatting.GOLD));
    }

    private static boolean fail(ServerPlayer p, String key) {
        p.sendOverlayMessage(Component.translatable("message.fatemagecraft." + key).withStyle(ChatFormatting.GRAY));
        return false;
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onTick(PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) tick(p);
        }

        /** Magic Resistance on the magus; the hero's move after the magus's blow. */
        @SubscribeEvent
        public static void onIncomingDamage(LivingIncomingDamageEvent event) {
            DamageSource src = event.getSource();
            if (event.getEntity() instanceof ServerPlayer p && hero(p) != null
                    && (src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC) || src.is(DamageTypeTags.WITCH_RESISTANT_TO)))
                event.setAmount(event.getAmount() * (1 - hero(p).magicResistance()));
            if (src.getEntity() instanceof ServerPlayer p && src.getDirectEntity() == p && src.is(DamageTypes.PLAYER_ATTACK)
                    && event.getEntity() != p && hero(p) != null)
                strike(p, event.getEntity());
        }

        /** Heracles within: God Hand carries the magus through one death, and the trance ends. Anyone else: it simply ends. */
        @SubscribeEvent
        public static void onDeath(LivingDeathEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || hero(p) == null) return;
            if (hero(p) != ServantKind.HERACLES) { end(p, false); return; }
            event.setCanceled(true);
            p.setHealth(p.getMaxHealth());
            end(p, true);
            MagicFx.shockwave(p.level(), p.position().add(0, 0.1, 0), 3f, NoblePhantasm.GOD_HAND.color);
            p.level().playSound(null, p, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 0.7f);
            p.sendOverlayMessage(Component.translatable("message.fatemagecraft.borrowed_god_hand").withStyle(ChatFormatting.GOLD));
        }

        @SubscribeEvent
        public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) end(p, false);
        }

        @SubscribeEvent
        public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
            if (event.getEntity() instanceof ServerPlayer p) end(p, true);
        }
    }
}
