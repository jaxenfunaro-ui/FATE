package com.fatemagecraft.astromancy;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.familiar.FamiliarCrafts;
import com.fatemagecraft.magecraft.craft.SignatureCraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.vfx.MagicFx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Astromancy (TYPE-MOON wiki, "Astromancy Magecraft"): "a Magecraft System focusing around the celestial
 * bodies", practised in the Clock Tower's eighth Department, "focusing on aspects such as predicting the
 * future and observing the stars".
 * <ul>
 *   <li>Flueger's way: "the twelve signs of the zodiac are engraved on his knives ... He can tell fortunes by
 *       handling the knives like cards", and with them "manipulate cause and effect within an extremely
 *       limited area. For example, things like creating a future where an opponent's attack doesn't hit".
 *       With the {@link ModItems#ZODIAC_KNIVES} carried, {@link Fortune} reads what means the caster harm
 *       and {@link TurnOfFate} makes the next blow aimed at them miss.</li>
 *   <li>The Animusphere way: Olga Marie, "engraving zodiac signs onto stones", chants "Stars, Cosmos, Gods,
 *       Animus, Antrum, Unverse, Anima, Animusphere" and summons "a miniature meteor shower", "with support
 *       from the other train passengers"; it "is dependent on the ambient mana". {@link MeteorShower} spends
 *       the {@link ModItems#ZODIAC_STONE}s carried, one meteor each, falling round where the caster looks,
 *       stronger by night ({@link #NIGHT}) and for every magus nearby with circuits open ({@link #HELPER}).</li>
 * </ul>
 * Gap-fills: what a fortune shows, how long Turn of Fate waits and that it spares one blow, how the knives
 * and stones are made, the meteors' number, strength and spread, the night and helper bonuses. Left out:
 * Planetary Roar and Planetary Aeon (Lostbelt-scale Ideal Magecraft).
 */
public final class Astromancy {
    private Astromancy() {}

    public static final int STAR_COLOR = 0xC8D8FF;
    public static final double FORTUNE_RANGE = 32;
    public static final float NIGHT = 1.5f;
    public static final float HELPER = 0.25f;
    public static final int MAX_STONES = 12;

    private static boolean carries(ServerPlayer p, net.minecraft.world.item.Item item) {
        if (p.hasInfiniteMaterials()) return true;
        for (ItemStack s : p.getInventory()) if (s.is(item)) return true;
        return false;
    }

    private static boolean knives(ServerPlayer p) {
        if (carries(p, ModItems.ZODIAC_KNIVES.get())) return true;
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.astromancy_no_knives").withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    /** The knives spin in the air round the caster, "mapping out a constellation". */
    private static void spin(ServerLevel level, ServerPlayer p) {
        Vec3 c = p.position().add(0, 1.4, 0);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            MagicFx.motes(level, c.add(Math.cos(a) * 1.2, Math.sin(a * 3) * 0.2, Math.sin(a) * 1.2), 2, 0.02, 0.0, STAR_COLOR);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.3f);
    }

    public static final class Fortune extends SignatureCraft {
        public Fortune() { super(null, null, 6f, 6f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!knives(caster)) return;
            spin(level, caster);
            List<LivingEntity> ill = foretell(caster, level, (int) (400 * mystery));
            if (ill.isEmpty()) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.fortune_clear").withStyle(ChatFormatting.AQUA));
                return;
            }
            LivingEntity near = ill.get(0);
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.fortune_ill", ill.size(), near.getDisplayName(),
                    (int) Math.sqrt(near.distanceToSqr(caster))).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** Those who mean the caster harm (hostile creatures and anything hunting them) glow; nearest first. */
    public static List<LivingEntity> foretell(ServerPlayer caster, ServerLevel level, int ticks) {
        List<LivingEntity> ill = level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(FORTUNE_RANGE),
                        e -> e != caster && e.isAlive() && (e instanceof Enemy || e instanceof Mob m && m.getTarget() == caster))
                .stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(caster))).toList();
        for (LivingEntity e : ill) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false, false));
        return ill;
    }

    public static final class TurnOfFate extends SignatureCraft {
        public TurnOfFate() { super(null, null, 20f, 20f, Target.SELF); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            if (!knives(caster)) return;
            spin(level, caster);
            caster.addEffect(new MobEffectInstance(ModEffects.TURN_OF_FATE, (int) (600 * mystery), 0, false, false, true));
        }
    }

    /** The future where the blow does not hit: one attack from anyone, arrow or spell, misses. Called on incoming damage. */
    public static boolean misses(LivingEntity victim, DamageSource src) {
        if (src.getEntity() == null || !victim.hasEffect(ModEffects.TURN_OF_FATE)) return false;
        victim.removeEffect(ModEffects.TURN_OF_FATE);
        if (victim.level() instanceof ServerLevel level) {
            MagicFx.motes(level, victim.getBoundingBox().getCenter(), 12, 0.5, 0.05, STAR_COLOR);
            level.playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.5f);
        }
        return true;
    }

    // ---- the Animusphere meteor shower --------------------------------------------------------

    /** How strong the shower is: by night, and with every magus near the caster lending their circuits. */
    public static float strength(ServerPlayer caster, ServerLevel level, float mystery) {
        int helpers = 0;
        for (ServerPlayer p : level.players())
            if (p != caster && p.distanceToSqr(caster) <= 64 && ModAttachments.get(p).circuitsActive()) helpers++;
        return mystery * (level.isDarkOutside() ? NIGHT : 1f) * (1f + HELPER * helpers)
                * com.fatemagecraft.field.WorkshopService.astromancyFactor(caster);
    }

    /** A meteor falling: where it lands, when, how hard, and who called it. */
    private record Meteor(Vec3 at, long lands, float power, ServerPlayer caster) {}

    // shortcut: falling meteors live in memory only; a restart drops the few still in the sky
    private static final Map<net.minecraft.resources.ResourceKey<Level>, List<Meteor>> SKY = new ConcurrentHashMap<>();

    public static int falling(ServerLevel level) { return SKY.getOrDefault(level.dimension(), List.of()).size(); }

    public static final class MeteorShower extends SignatureCraft {
        public MeteorShower() { super(null, null, 60f, 60f, Target.AIMED); }

        @Override
        public void perform(ServerPlayer caster, ServerLevel level, MagusData data, float mystery) {
            int stones = 0;
            for (ItemStack s : caster.getInventory()) if (s.is(ModItems.ZODIAC_STONE.get())) stones += s.getCount();
            stones = caster.hasInfiniteMaterials() ? MAX_STONES : Math.min(MAX_STONES, stones);
            if (stones == 0) {
                caster.sendSystemMessage(Component.translatable("message.fatemagecraft.meteor_no_stones").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            FamiliarCrafts.consume(caster, s -> s.is(ModItems.ZODIAC_STONE.get()), stones);
            call(caster, level, aimEnd(caster, 48), stones, strength(caster, level, mystery));
            caster.sendSystemMessage(Component.translatable("message.fatemagecraft.meteor_chant").withStyle(ChatFormatting.AQUA));
        }
    }

    /** Calls {@code count} meteors down round {@code at}, one every few ticks. */
    public static void call(ServerPlayer caster, ServerLevel level, Vec3 at, int count, float power) {
        var r = level.getRandom();
        List<Meteor> sky = SKY.computeIfAbsent(level.dimension(), k -> new CopyOnWriteArrayList<>());
        for (int i = 0; i < count; i++) {
            Vec3 p = at.add((r.nextDouble() - 0.5) * 10, 0, (r.nextDouble() - 0.5) * 10);
            sky.add(new Meteor(p, level.getGameTime() + 20 + 6L * i, power, caster));
        }
        MagicFx.circle(caster, 40, STAR_COLOR, 12);   // the twelve signs
        level.playSound(null, caster.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.6f);
    }

    /** Each tick: meteors streak down and strike. */
    public static void fall(ServerLevel level) {
        List<Meteor> sky = SKY.get(level.dimension());
        if (sky == null || sky.isEmpty()) return;
        long now = level.getGameTime();
        for (Meteor m : sky) {
            if (m.lands > now) continue;
            sky.remove(m);
            Vec3 from = m.at.add(6, 30, 6);
            MagicFx.stream(level, MagicFx.mote(STAR_COLOR), from, m.at, 3);
            MagicFx.shockwave(level, m.at.add(0, 0.1, 0), 3f, 0xFFD8A0);
            level.explode(m.caster, m.at.x, m.at.y, m.at.z, 1.5f * m.power, false, Level.ExplosionInteraction.NONE);
            DamageSource src = level.damageSources().indirectMagic(m.caster, m.caster);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(m.at, m.at).inflate(2.5),
                    e -> e != m.caster && e.isAlive())) e.hurtServer(level, src, 6f * m.power);
        }
    }

    @EventBusSubscriber(modid = FateMagecraft.MOD_ID)
    public static final class Events {
        private Events() {}

        @SubscribeEvent
        public static void onLevelTick(LevelTickEvent.Post event) {
            if (event.getLevel() instanceof ServerLevel level) fall(level);
        }
    }
}
