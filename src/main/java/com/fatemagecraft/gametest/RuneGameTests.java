package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.association.Admission;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.craft.Runes;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModEntities;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for Rune Magecraft, each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class RuneGameTests {
    private RuneGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("runes_futhark_rights", () -> TestArena.arena(RuneGameTests::futharkRights));
        TESTS.register("runes_carved", () -> TestArena.arena(RuneGameTests::carved));
        TESTS.register("runes_quick", () -> TestArena.arena(RuneGameTests::quick));
        TESTS.register("runes_unnamed", () -> TestArena.arena(RuneGameTests::unnamed));
        TESTS.register("runes_resurrection", () -> TestArena.arena(RuneGameTests::resurrection));
        TESTS.register("runes_barrier", () -> TestArena.arena(RuneGameTests::barrier));
        TESTS.register("runes_ward_the_dead", () -> TestArena.arena(RuneGameTests::wardTheDead));
        TESTS.register("runes_ath_ngabla", () -> TestArena.arena(RuneGameTests::athNGabla));
        TESTS.register("runes_lens_and_armour", () -> TestArena.arena(RuneGameTests::lensAndArmour));
        TESTS.register("runes_enforcer", () -> TestArena.arena(RuneGameTests::enforcer));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void futharkRights(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        p.getInventory().clearContent();
        h.assertFalse(Runes.buyRights(p), "only the Association sells the rights");
        for (int i = 0; i < Admission.EXAM_CRAFTS; i++) d.learn(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "exam_" + i));
        Admission.invite(p);
        h.assertFalse(Runes.buyRights(p), "the rights are sold at a clerk's desk");
        h.spawnWithNoFreeWill(ModEntities.ASSOCIATION_CLERK.get(), new BlockPos(2, 1, 0));
        h.assertFalse(Runes.buyRights(p), "and not for nothing");
        p.getInventory().add(new ItemStack(Items.EMERALD, Runes.RIGHTS_PRICE));
        h.assertTrue(Runes.buyRights(p), "a member buys Touko's Futhark rights");
        h.assertTrue(Runes.futhark().stream().allMatch(d::knows), "and knows every Futhark rune");
        h.assertTrue(!p.getInventory().hasAnyOf(java.util.Set.of(Items.EMERALD)), "the price is paid");
        h.assertFalse(Runes.buyRights(p), "the rights are bought once");
        h.succeed();
    }

    private static void carved(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();
        p.getInventory().clearContent();
        var z = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 5));
        z.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2000, 0));

        // Sowilo on a foe: flames that ignore its fire resistance
        ModMagecraft.SOWILO.get().perform(p, level, d, 1f);
        h.assertTrue(z.hasEffect(ModEffects.SOWILO), "Sowilo is carved on the zombie");

        // Kenaz: night sight, and the zombie shown
        ModMagecraft.KENAZ.get().perform(p, level, d, 1f);
        h.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION) && z.hasEffect(MobEffects.GLOWING), "Kenaz sharpens the sight");

        // Berkanan needs a stone
        z.removeEffect(MobEffects.GLOWING);
        ModMagecraft.BERKANAN.get().perform(p, level, d, 1f);
        h.assertFalse(z.hasEffect(MobEffects.GLOWING), "no stone, no tracking rune");
        p.getInventory().add(new ItemStack(Items.COBBLESTONE, 2));
        ModMagecraft.BERKANAN.get().perform(p, level, d, 1f);
        h.assertTrue(z.hasEffect(MobEffects.GLOWING) && p.getInventory().countItem(Items.COBBLESTONE) == 1, "the carved stone marks the zombie");

        // Eihwaz: bare fists harden, a held sword is not a fist
        ModMagecraft.EIHWAZ.get().perform(p, level, d, 1f);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);   // the leftover stone sits in the hand
        h.assertTrue(Runes.Eihwaz.hardened(p) == Runes.Eihwaz.BLOW, "Eihwaz hardens the fists");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        h.assertTrue(Runes.Eihwaz.hardened(p) == 0f, "not a held weapon");

        // Sowilo into the air: the Sun scatters the darkness of magecraft
        p.addEffect(new MobEffectInstance(ModEffects.SHADOW_PINNED, 200, 0));
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0));
        p.setXRot(-90f);
        ModMagecraft.SOWILO.get().perform(p, level, d, 1f);
        h.assertTrue(!p.hasEffect(ModEffects.SHADOW_PINNED) && !p.hasEffect(MobEffects.DARKNESS), "the Sun scatters the darkness");

        float before = z.getHealth();
        h.succeedWhen(() -> h.assertTrue(z.getHealth() < before || !z.isAlive(), "Sowilo's flames wound it despite its fire resistance"));
    }

    private static void quick(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        d.learn(ModMagecraft.ANSUZ.getId());
        h.assertTrue(AriaChant.start(p, ModMagecraft.ANSUZ.get(), AriaTier.FULL_ARIA), "Ansuz is carved");
        h.assertTrue(d.ariaTier() == AriaTier.SINGLE_LINE, "a rune takes one verse at most, whatever Aria is chosen");
        AriaChant.cancel(p, d, "message.fatemagecraft.chant_cancelled");
        h.succeed();
    }

    private static void unnamed(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();
        var z = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 5));

        ModMagecraft.LEG_RUNE.get().perform(p, level, d, 1f);
        h.assertTrue(p.hasEffect(MobEffects.SPEED), "the leg rune quickens the legs");

        p.setHealth(5f);
        ModMagecraft.HEALING_RUNE.get().perform(p, level, d, 1f);
        h.assertTrue(p.getHealth() > 5f, "the healing rune mends");

        ModMagecraft.HEEL_WARD.get().perform(p, level, d, 1f);
        var blow = level.damageSources().mobAttack(z);
        h.assertTrue(Runes.HeelWard.stops(p, blow), "the heel ward stops a blow");
        h.assertFalse(Runes.HeelWard.stops(p, blow), "but only one");

        ModMagecraft.LOOK_AWAY.get().perform(p, level, d, 1f);
        h.assertTrue(Runes.LookAway.unnoticed(p), "the look-away rune hides the caster from notice");
        Runes.LookAway.struck(p);
        h.assertFalse(Runes.LookAway.unnoticed(p), "striking breaks the look-away rune");

        ModMagecraft.ICE_THORNS.get().perform(p, level, d, 1f);
        h.assertTrue(z.hasEffect(ModEffects.BOUND) && z.getTicksFrozen() >= z.getTicksRequiredToFreeze(), "thorns of ice entrap the zombie");
        h.succeed();
    }

    private static void resurrection(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();
        h.assertFalse(Runes.futhark().contains(ModMagecraft.RESURRECTION_RUNE.getId()), "the rights do not teach Resurrection");
        ModMagecraft.RESURRECTION_RUNE.get().perform(p, level, d, 1f);
        h.assertTrue(Runes.Resurrection.carried(p), "the rune is carved beforehand");
        p.hurtServer(level, level.damageSources().magic(), 1000f);
        h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "her heart stops, and the rune raises her whole");
        h.assertFalse(Runes.Resurrection.carried(p), "the rune is spent");
        h.succeed();
    }

    private static void barrier(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 4.5, 4.5);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();
        var far = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(4, 1, 12));
        var blow = level.damageSources().mobAttack(far);

        h.assertFalse(Runes.blocks(p, blow, 4f), "no barrier yet");
        ModMagecraft.TIWAZ.get().perform(p, level, d, 1f);
        h.assertTrue(Runes.blocks(p, blow, 4f), "Tiwaz stops a blow from outside");
        Runes.shadowStrike = true;
        h.assertFalse(Runes.blocks(p, blow, 4f), "but not the Shadow");
        Runes.shadowStrike = false;
        h.assertFalse(Runes.blocks(p, blow, 100f) && Runes.blocks(p, blow, 1f), "a barrier breaks when its hold is spent");

        // Cú's barrier needs runes to carve
        int before = Runes.barriers(level).size();
        ModMagecraft.RUNE_BARRIER.get().perform(p, level, d, 1f);
        h.assertTrue(Runes.barriers(level).size() == before, "too few runes, no barrier");
        Runes.futhark().forEach(d::learn);
        ModMagecraft.RUNE_BARRIER.get().perform(p, level, d, 1f);
        var all = Runes.barriers(level);
        h.assertTrue(all.size() == before + 1 && all.get(all.size() - 1).hold() == Runes.RuneBarrier.HOLD_PER_RUNE * Runes.futhark().size(),
                "every rune carved holds the barrier stronger");
        h.assertTrue(Runes.blocks(p, blow, 50f), "it holds against a great blow");
        h.succeed();
    }

    private static void wardTheDead(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, com.fatemagecraft.registry.ModBlocks.BOUNDED_FIELD_STONE.get().defaultBlockState()
                .setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE, com.fatemagecraft.field.BoundedFieldMode.ALARM));
        var be = (com.fatemagecraft.field.BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        be.claim(p);
        be.setPrana(100);
        var dead = h.spawn(ModEntities.THE_DEAD.get(), new BlockPos(5, 1, 2));
        var zombie = h.spawn(EntityTypes.ZOMBIE, new BlockPos(2, 1, 5));
        h.runAfterDelay(2, () -> {   // the stone registers its field once loaded
            dead.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            zombie.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            Runes.Wards.keepOutTheDead(h.getLevel());
            h.assertTrue(dead.getDeltaMovement().x > 0.5, "the runestone drives the Dead out");
            h.assertTrue(zombie.getDeltaMovement().horizontalDistanceSqr() < 0.01, "an ordinary zombie is left alone");
            h.succeed();
        });
    }

    private static void athNGabla(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 2.5, 2.5);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();
        var foe = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(6, 1, 2));
        var other = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(2, 1, 9));

        ModMagecraft.ATH_NGABLA.get().perform(p, level, d, 1f);
        h.assertTrue(Runes.duels(level).isEmpty(), "Ath nGabla is carved in runes the caster must know");
        var duel = Runes.AthNGabla.bind(level, p, foe, 200);
        h.assertTrue(Runes.duels(level).size() == 1, "the four runes bind the two to a duel");

        h.assertTrue(Runes.outsideTheDuel(foe, level.damageSources().mobAttack(other)), "no one else's blow reaches a duellist");
        h.assertTrue(Runes.outsideTheDuel(p, level.damageSources().mobAttack(other)), "nor the caster");
        h.assertFalse(Runes.outsideTheDuel(foe, level.damageSources().playerAttack(p)), "the duellists fight each other freely");
        h.assertFalse(Runes.outsideTheDuel(other, level.damageSources().playerAttack(p)), "outsiders are not shielded");

        var c = duel.center();
        foe.teleportTo(c.x + duel.radius() + 3, c.y, c.z);
        foe.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        Runes.Wards.hold(level, duel);
        h.assertTrue(foe.getDeltaMovement().x < -0.5, "the target cannot refuse combat: it is drawn back into the ring");

        foe.kill(level);
        h.assertTrue(Runes.duels(level).isEmpty(), "the duel ends when one falls");
        h.succeed();
    }

    private static void lensAndArmour(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 2.5, 2.5);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();

        h.assertTrue(Runes.amplify(p, 1f) == 1f, "no lens, no amplifying");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(com.fatemagecraft.registry.ModItems.RUNE_LENS.get()));
        h.assertTrue(Runes.amplify(p, 1f) == Runes.LENS_FACTOR, "the lens amplifies the carved rune");
        h.assertTrue(p.getOffhandItem().getDamageValue() == 1, "and wears a little");

        ModMagecraft.RUNE_ARMOUR.get().perform(p, level, d, 1f);
        h.assertTrue(Runes.RuneArmour.pieces(p) == 0, "nothing worn, nothing carved");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        ModMagecraft.RUNE_ARMOUR.get().perform(p, level, d, 1f);
        h.assertTrue(Runes.RuneArmour.pieces(p) == 2, "the armour worn is carved");
        h.assertTrue(Math.abs(Runes.RuneArmour.magicFactor(p, level.damageSources().magic()) - 0.8f) < 1e-4, "runic protections soften magic");
        h.assertTrue(Runes.RuneArmour.magicFactor(p, level.damageSources().generic()) == 1f, "but not a plain blow");

        var warded = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(5, 1, 2));
        var bare = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 5));
        ItemStack helm = new ItemStack(Items.IRON_HELMET);
        Runes.RuneArmour.carveInto(helm);
        warded.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, helm);
        var stone = com.fatemagecraft.eye.MysticEyeType.PETRIFICATION;
        h.assertFalse(com.fatemagecraft.eye.EyeService.reaches(p, warded, stone), "runes counter even the Mystic Eyes of Petrification");
        h.assertTrue(com.fatemagecraft.eye.EyeService.reaches(p, bare, stone), "an uncarved creature is still seen");
        h.succeed();
    }

    private static void enforcer(GameTestHelper h) {
        var level = h.getLevel();
        var e = h.spawnWithNoFreeWill(ModEntities.ENFORCER.get(), new BlockPos(2, 1, 2));
        var quarry = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(6, 1, 2));

        e.runeTurn(quarry);
        h.assertTrue(e.hasEffect(MobEffects.SPEED) && e.hasEffect(ModEffects.EIHWAZ) && e.hasEffect(ModEffects.HEEL_WARD),
                "legs, gloves and heel are carved first, as Bazett does");
        h.assertTrue(Runes.Eihwaz.hardened(e) > 0, "the hardened gloves strike harder");
        h.assertTrue(Runes.HeelWard.stops(e, level.damageSources().mobAttack(quarry)), "the heel ward stops a blow");
        e.runeTurn(quarry);
        h.assertTrue(e.hasEffect(ModEffects.HEEL_WARD), "and is carved again");

        float hp = quarry.getHealth();
        e.runeTurn(quarry);
        h.assertTrue(quarry.getHealth() < hp, "then Ansuz or Ice Thorns at the quarry");

        e.setHealth(10f);
        e.runeTurn(quarry);
        h.assertTrue(e.getHealth() > 10f, "a Healing Rune when badly hurt");
        h.succeed();
    }
}
