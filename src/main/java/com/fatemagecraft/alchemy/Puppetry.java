package com.fatemagecraft.alchemy;

import com.fatemagecraft.eye.EyeBond;
import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.familiar.FamiliarCrafts;
import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.familiar.FamiliarService;
import com.fatemagecraft.familiar.FamiliarTypes;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.network.MagusSync;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.registry.ModEffects;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Puppetry, after Touko Aozaki (TYPE-MOON wiki, "Touko Aozaki"). After the seventeenth century
 * "automata suitable for combat became harder to produce", but Touko "mass produce[s] puppets of that
 * quality to serve as disposable fodder"; she "is even able to create automata equipped with Mystic
 * Eyes", and keeps "a mechanical bird puppet Familiar made of brass and with eyes of rubies". She
 * studied under Inorai Valualeta, Lord of the Creation department.
 *
 * <p>The Doll-maker's Bench builds what the magus holds out to it: an empty hand a combat puppet, a
 * ruby a brass bird, a Mystic Eye an eye automaton, a Blood Vial a {@link PuppetBody}. Each takes its parts from the inventory and some
 * Od. The puppet is an item until used; then it is a familiar ({@link FamiliarKind#puppet()}), at most
 * {@value #MAX_PUPPETS} at once. Picked up or dismissed, it is an item again.
 *
 * <p>Gap-fills: the bench, the parts and Od, the cap, that the eye loses its attunement when set into
 * a doll, and what each eye does through a puppet (one second of its gaze each second).
 */
public final class Puppetry {
    private Puppetry() {}

    public static final int MAX_PUPPETS = 6;
    private static final int COLOR = 0xC8A882;

    private record Part(Predicate<ItemStack> test, int count) {}

    private static Part[] parts(FamiliarKind kind) {
        return switch (kind) {
            case BRASS_BIRD -> new Part[]{new Part(s -> s.is(ModItems.RUBY.get()), 2), new Part(s -> s.is(Items.COPPER_INGOT), 4)};
            case EYE_AUTOMATON -> new Part[]{new Part(s -> s.is(ItemTags.PLANKS), 4), new Part(s -> s.is(Items.STRING), 2),
                    new Part(s -> s.is(Items.IRON_INGOT), 2)};
            default -> new Part[]{new Part(s -> s.is(ItemTags.PLANKS), 4), new Part(s -> s.is(Items.STRING), 2),
                    new Part(s -> s.is(Items.IRON_INGOT), 1)};
        };
    }

    private static float od(FamiliarKind kind) {
        return switch (kind) { case BRASS_BIRD -> 15f; case EYE_AUTOMATON -> 20f; default -> 10f; };
    }

    /** Eyes a puppet can use: not the receptive ones, and not the lines of death. */
    public static boolean fits(MysticEyeType eye) {
        return eye.kind() != MysticEyeType.Kind.PASSIVE && eye != MysticEyeType.DEATH_PERCEPTION;
    }

    /** What the bench builds for the held item, or null if it builds nothing from it. */
    public static @Nullable FamiliarKind design(ItemStack held) {
        if (held.isEmpty()) return FamiliarKind.COMBAT_PUPPET;
        if (held.is(ModItems.RUBY.get())) return FamiliarKind.BRASS_BIRD;
        if (held.getItem() instanceof MysticEyeItem) return FamiliarKind.EYE_AUTOMATON;
        return null;
    }

    /** Whether the bench builds anything from what is held out to it. */
    public static boolean buildsFrom(ItemStack held) {
        return design(held) != null || held.is(ModItems.BLOOD_VIAL.get());
    }

    private static final Part[] BODY = {new Part(s -> s.is(Items.CLAY_BALL), 8), new Part(s -> s.is(Items.GOLD_INGOT), 2),
            new Part(s -> s.is(Items.DIAMOND), 1)};
    public static final float BODY_OD = 50f;

    /** Takes the parts and Od, or says what is missing. */
    private static boolean take(ServerPlayer p, Part[] parts, float od, String needs) {
        MagusData d = ModAttachments.get(p);
        if (!d.isAwakened()) { say(p, "message.fatemagecraft.puppet_not_magus"); return false; }
        if (p.hasInfiniteMaterials()) return true;
        for (Part part : parts) if (count(p, part.test()) < part.count()) { say(p, needs); return false; }
        if (d.od() < od) { say(p, "message.fatemagecraft.puppet_needs_od", (int) od); return false; }
        for (Part part : parts) FamiliarCrafts.consume(p, part.test(), part.count());
        d.setOd(d.od() - od);
        MagusSync.sendNow(p);
        return true;
    }

    /** The Doll-maker's Bench: builds what {@code held} chooses. True if something was made. */
    public static boolean build(ServerPlayer p, ItemStack held, BlockPos bench) {
        if (held.is(ModItems.BLOOD_VIAL.get())) {
            if (!take(p, BODY, BODY_OD, "message.fatemagecraft.puppet_needs_body")) return false;
            held.consume(1, p);
            ItemStack body = new ItemStack(ModItems.PUPPET_BODY.get());
            body.set(ModDataComponents.PUPPET_OWNER.get(), p.getUUID());
            return finish(p, body, bench);
        }
        FamiliarKind kind = design(held);
        if (kind == null) return false;
        MysticEyeType eye = held.getItem() instanceof MysticEyeItem e ? e.type() : null;
        if (eye != null && !fits(eye)) { say(p, "message.fatemagecraft.puppet_eye_unfit"); return false; }
        if (!take(p, parts(kind), od(kind), "message.fatemagecraft.puppet_needs_" + kind.id())) return false;
        if (eye != null) held.consume(1, p);
        return finish(p, item(kind, eye), bench);
    }

    private static boolean finish(ServerPlayer p, ItemStack out, BlockPos bench) {
        if (!p.getInventory().add(out)) p.spawnAtLocation(p.level(), out);
        Vec3 top = Vec3.atCenterOf(bench).add(0, 0.6, 0);
        MagicFx.motes(p.level(), top, 14, 0.3, 0.04, COLOR);
        p.level().playSound(null, bench, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1f, 1.1f);
        p.sendSystemMessage(Component.translatable("message.fatemagecraft.puppet_built", out.getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    private static int count(Player p, Predicate<ItemStack> test) {
        var inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (test.test(inv.getItem(i))) n += inv.getItem(i).getCount();
        return n;
    }

    public static ItemStack item(FamiliarKind kind, @Nullable MysticEyeType eye) {
        ItemStack s = new ItemStack(switch (kind) {
            case BRASS_BIRD -> ModItems.BRASS_BIRD.get();
            case EYE_AUTOMATON -> ModItems.EYE_AUTOMATON.get();
            default -> ModItems.COMBAT_PUPPET.get();
        });
        if (eye != null) s.set(ModDataComponents.AUTOMATON_EYE.get(), eye);
        return s;
    }

    /** The puppet as an item again, its eye still set in it. */
    public static ItemStack asItem(FamiliarEntity f) {
        return item(f.kind(), eyeOf(f));
    }

    public static @Nullable MysticEyeType eyeOf(FamiliarEntity f) {
        return f.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MysticEyeItem e ? e.type() : null;
    }

    /** Using a puppet item sets the doll down as a familiar. True if it was. */
    public static boolean release(ServerPlayer p, ItemStack stack, FamiliarKind kind) {
        if (FamiliarService.familiars(p).stream().filter(f -> f.kind().puppet()).count() >= MAX_PUPPETS) {
            say(p, "message.fatemagecraft.familiar_too_many", MAX_PUPPETS);
            return false;
        }
        MysticEyeType eye = stack.get(ModDataComponents.AUTOMATON_EYE.get());
        if (kind == FamiliarKind.EYE_AUTOMATON && eye == null) return false;
        Vec3 look = p.getViewVector(1f);
        Vec3 at = p.position().add(look.x * 1.2, kind.flying ? 1.6 : 0, look.z * 1.2);
        FamiliarEntity f = FamiliarEntity.spawn(p.level(), FamiliarTypes.of(kind), p, at);
        if (eye != null) f.setItemSlot(EquipmentSlot.HEAD, EyeService.eyeItem(eye, EyeBond.NONE));
        stack.consume(1, p);
        p.level().playSound(null, p, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1f, 1.2f);
        return true;
    }

    /** One second of an eye automaton's gaze on its prey (contact eyes need a player to look back). */
    public static void gaze(ServerLevel level, FamiliarEntity a, LivingEntity target) {
        MysticEyeType eye = eyeOf(a);
        if (eye == null || !(a.owner() instanceof ServerPlayer owner)) return;
        if (com.fatemagecraft.magecraft.craft.Runes.RuneArmour.wards(target)) return;   // Cú's runes counter Mystic Eyes
        if (target instanceof Player tp && (!owner.canHarmPlayer(tp)
                || eye.kind() == MysticEyeType.Kind.CONTACT && (!EyeService.looksAt(tp, a) || EyeService.wearsKillers(tp)))) return;
        MagicFx.stream(level, MagicFx.mote(eye.rank().color(level.getGameTime())), a.getEyePosition(), target.getEyePosition(), 1);
        switch (eye) {
            case CHARM, ILLUSION, ENCHANTMENT -> {
                if (target instanceof Mob m) EyeService.beguile(m, 100);
                else target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0, false, false, true));
            }
            case BINDING -> {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 3, true, false, true));
                target.addEffect(new MobEffectInstance(ModEffects.BOUND, 30, 0, true, false, true));
            }
            case FLAME -> target.igniteForSeconds(3);
            case JINX -> {
                target.addEffect(new MobEffectInstance(ModEffects.MISFORTUNE, 300, 0, false, false, true));
                target.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 300, 0, false, false, true));
            }
            case COMPULSION -> { if (target instanceof Mob m && !m.hasEffect(ModEffects.BEGUILED)) EyeService.compel(m, level); }
            case DISTORTION -> {
                target.hurtServer(level, level.damageSources().indirectMagic(a, owner), 2f);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false, true));
            }
            case PETRIFICATION -> EyeService.petrify(owner, level, target);
            default -> {}
        }
    }

    private static void say(ServerPlayer p, String key, Object... args) {
        p.sendSystemMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }
}
