package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.witchcraft.BroomFlight;
import com.fatemagecraft.witchcraft.GoblinNest;
import com.fatemagecraft.witchcraft.Herbalism;
import com.fatemagecraft.witchcraft.Sacrifice;
import com.fatemagecraft.witchcraft.WitchCrafts;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for witchcraft (Black Magic), each bound to a test_instance JSON. */
public final class WitchcraftGameTests {
    private WitchcraftGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("witchcraft_sacrifice", () -> TestArena.arena(WitchcraftGameTests::sacrifice));
        TESTS.register("witchcraft_curses", () -> TestArena.arena(WitchcraftGameTests::curses));
        TESTS.register("witchcraft_herbalism", () -> TestArena.arena(WitchcraftGameTests::herbalism));
        TESTS.register("witchcraft_broom", () -> TestArena.arena(WitchcraftGameTests::broom));
        TESTS.register("witchcraft_goblin_nest", () -> TestArena.arena(WitchcraftGameTests::goblinNest));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void sacrifice(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var d = ModAttachments.get(p);
        var level = h.getLevel();
        var rite = ModMagecraft.SACRIFICE.get();
        p.setXRot(-90);   // looking at the sky: nothing aimed at, so the offering is one's own blood
        rite.perform(p, level, d, 1f);
        h.assertTrue(Sacrifice.power(p) == 0, "the sacrifice is made in the Workshop");

        BlockPos core = new BlockPos(6, 1, 6);
        h.setBlock(core, ModBlocks.WORKSHOP_CORE.get());
        var ws = (com.fatemagecraft.field.WorkshopBlockEntity) level.getBlockEntity(h.absolutePos(core));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(p, ws);
            float hp = p.getHealth();
            rite.perform(p, level, d, 1f);
            h.assertTrue(Sacrifice.power(p) == Sacrifice.BLOOD && p.getHealth() < hp, "Ayaka's substitute: her own blood");
            h.assertTrue(Sacrifice.thread(p) == 0, "own blood ties no knot");
            rite.perform(p, level, d, 1f);
            h.assertTrue(Sacrifice.power(p) == Sacrifice.BLOOD, "one rite a day gives power");

            var s = Sacrifice.state(p);
            p.setData(ModAttachments.WITCH, new Sacrifice.State(s.power(), -1, s.knots(), s.tiedOn()));   // the next morning
            var cow = h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 1));
            p.lookAt(EntityAnchorArgument.Anchor.EYES, cow.position().add(0, 0.6, 0));
            rite.perform(p, level, d, 1f);
            h.assertFalse(cow.isAlive(), "the animal is offered");
            h.assertTrue(Sacrifice.power(p) == Sacrifice.BLOOD + Sacrifice.ANIMAL, "and its life stored");
            h.assertTrue(Sacrifice.thread(p) == 1, "a life ties a knot");

            h.assertTrue(Sacrifice.spend(p, 5) && Sacrifice.power(p) == Sacrifice.BLOOD + Sacrifice.ANIMAL - 5, "witch crafts spend it");
            h.assertFalse(Sacrifice.spend(p, 999), "but not more than is stored");

            h.assertTrue(Sacrifice.mysteryFactor(p) == 1f, "a thin thread does no harm");
            long today = level.getGameTime() / 24000;
            p.setData(ModAttachments.WITCH, new Sacrifice.State(0, today, Sacrifice.THICK + 4, today));
            h.assertTrue(Sacrifice.mysteryFactor(p) < 1f, "too many sacrifices: the family declines");
            h.assertTrue(Sacrifice.state(p).knotsOn(today + 4L * Sacrifice.LOOSEN_DAYS) == Sacrifice.THICK, "the knots loosen with the days");
        }).thenSucceed();
    }

    private static void curses(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var d = ModAttachments.get(p);
        var level = h.getLevel();
        p.getInventory().clearContent();
        long today = level.getGameTime() / 24000;
        p.setData(ModAttachments.WITCH, new Sacrifice.State(100, today, 0, today));
        var pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 1, 1));
        p.lookAt(EntityAnchorArgument.Anchor.EYES, pig.position().add(0, 0.5, 0));

        float hp = pig.getHealth();
        ModMagecraft.RAVEN_FEATHER.get().perform(p, level, d, 1f);
        h.assertTrue(pig.getHealth() == hp, "no feather, no bullet");
        p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER));
        ModMagecraft.RAVEN_FEATHER.get().perform(p, level, d, 1f);
        h.assertTrue(pig.getHealth() < hp && !p.getInventory().contains(net.minecraft.world.item.Items.FEATHER.getDefaultInstance()), "Ayaka's feather bullet, the feather spent");
        pig.setHealth(pig.getMaxHealth());

        ModMagecraft.LETHAL_POISON.get().perform(p, level, d, 1f);
        h.assertTrue(pig.hasEffect(MobEffects.WITHER) && Sacrifice.power(p) == 85, "lethal poison, paid in sacrificial power");
        ModMagecraft.AMPLIFY_PAIN.get().perform(p, level, d, 1f);
        h.assertTrue(WitchCrafts.painFactor(pig) == WitchCrafts.PAIN, "pain amplified");
        ModMagecraft.HUNT_PREY.get().perform(p, level, d, 1f);
        h.assertTrue(pig.hasEffect(MobEffects.GLOWING), "the prey is marked");
        p.addEffect(new MobEffectInstance(ModEffects.MISFORTUNE, 600));
        ModMagecraft.LOAN_OF_MISFORTUNE.get().perform(p, level, d, 1f);
        h.assertTrue(pig.hasEffect(ModEffects.MISFORTUNE) && !p.hasEffect(ModEffects.MISFORTUNE), "the curser's misfortune is loaned out");

        p.setData(ModAttachments.WITCH, new Sacrifice.State(0, today, 0, today));
        pig.removeAllEffects();
        ModMagecraft.LETHAL_POISON.get().perform(p, level, d, 1f);
        h.assertFalse(pig.hasEffect(MobEffects.WITHER), "no sacrifice, no curse");

        p.setData(ModAttachments.WITCH, new Sacrifice.State(100, today, 0, today));
        pig.addEffect(new MobEffectInstance(ModEffects.CURSE_RETURN, 600));
        ModMagecraft.AMPLIFY_PAIN.get().perform(p, level, d, 1f);
        h.assertTrue(p.hasEffect(ModEffects.AMPLIFIED_PAIN) && !pig.hasEffect(ModEffects.AMPLIFIED_PAIN), "Halri's way: the curse turns back");

        p.removeAllEffects();
        int owed = WitchCrafts.owed(p);
        WitchCrafts.owe(p, ModMagecraft.LETHAL_POISON.get(), 0.5f, level.getGameTime());
        WitchCrafts.repay(level.getServer(), level.getGameTime());
        h.assertTrue(p.hasEffect(MobEffects.WITHER) && WitchCrafts.owed(p) == owed, "the curse rains down on the curser");

        ModMagecraft.CONCEALMENT.get().perform(p, level, d, 1f);
        h.assertTrue(p.hasEffect(MobEffects.INVISIBILITY), "concealment of oneself");
        h.succeed();
    }

    private static void herbalism(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        var inv = p.getInventory();
        BlockPos cauldron = new BlockPos(3, 2, 3);
        h.setBlock(cauldron, ModBlocks.WITCH_CAULDRON.get());
        var at = h.absolutePos(cauldron);
        var bottle = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE, 4);
        inv.add(new net.minecraft.world.item.ItemStack(ModItems.MANDRAKE_ROOT.get(), 2));
        inv.add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLISTERING_MELON_SLICE));
        h.assertTrue(Herbalism.brew(p, level, at, bottle).isEmpty(), "a cold cauldron brews nothing");
        h.assertTrue(bottle.getCount() == 4, "and takes nothing");

        h.setBlock(cauldron.below(), net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
        var healing = Herbalism.brew(p, level, at, bottle);
        h.assertTrue(healing.is(ModItems.HEALING_MEDICINE.get()) && bottle.getCount() == 3, "mandrake and melon brew a healing medicine");
        h.assertTrue(!inv.contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLISTERING_MELON_SLICE)), "the herbs are used up");
        h.assertTrue(Herbalism.brew(p, level, at, bottle).isEmpty(), "one mandrake root alone brews nothing");

        p.setHealth(4f);
        new net.minecraft.world.item.ItemStack(ModItems.HEALING_MEDICINE.get()).finishUsingItem(level, p);
        h.assertTrue(p.hasEffect(MobEffects.REGENERATION), "the medicine heals");

        inv.add(new net.minecraft.world.item.ItemStack(ModItems.BELLADONNA.get(), 2));
        inv.add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SLIME_BALL));
        var ointment = Herbalism.brew(p, level, at, bottle);
        h.assertTrue(ointment.is(ModItems.WITCH_OINTMENT.get()), "belladonna, mandrake and a slime ball make the witch's ointment");
        ointment.finishUsingItem(level, p);
        double g = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY);
        h.assertTrue(Math.abs(g - 0.08 / 6) < 1e-6, "the ointment lowers gravity to a sixth, was " + g);

        inv.add(new net.minecraft.world.item.ItemStack(ModItems.MANDRAKE_ROOT.get(), 2));
        inv.add(new net.minecraft.world.item.ItemStack(ModItems.BELLADONNA.get()));
        inv.add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE));
        h.assertTrue(Herbalism.brew(p, level, at, bottle).is(ModItems.ANTI_AGING_MEDICINE.get()), "Botany's anti-aging medicine");
        inv.add(new net.minecraft.world.item.ItemStack(ModItems.ANTI_AGING_MEDICINE.get()));
        h.assertTrue(Herbalism.sell(p) == 2 * Herbalism.PRICE, "the Association buys it dear");
        h.assertTrue(Herbalism.sell(p) == 0, "and only what is carried");
        h.succeed();
    }

    private static void broom(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 4.5, 4.5);
        var d = ModAttachments.get(p);
        var level = h.getLevel();
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 6, 4.5));
        p.snapTo(at.x, at.y, at.z, 0, 0);   // in the air, facing +Z
        p.setOnGround(false);
        var jet = ModMagecraft.JET_METHOD.get();
        jet.perform(p, level, d, 1f);
        h.assertTrue(p.getDeltaMovement().length() < 1, "no broom, no flight");

        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ModItems.BROOM.get()));
        p.setDeltaMovement(0, -1, 0);
        BroomFlight.tick(p);
        h.assertTrue(p.getDeltaMovement().y >= BroomFlight.SINK - 1e-6, "the broom hovers: a slow sink");
        p.addEffect(new MobEffectInstance(ModEffects.WITCH_OINTMENT, 200));
        p.setDeltaMovement(0, -1, 0);
        BroomFlight.tick(p);
        h.assertTrue(p.getDeltaMovement().y >= 0, "with the ointment it holds its height");

        jet.perform(p, level, d, 1f);
        h.assertTrue(p.getDeltaMovement().z > 2, "the Jet Method: the greatest speed, was " + p.getDeltaMovement());
        ModMagecraft.ETHER_SAIL.get().perform(p, level, d, 1f);
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        BroomFlight.tick(p);
        h.assertTrue(BroomFlight.flight(p).mode() == BroomFlight.Mode.SAIL && p.getDeltaMovement().z > 0, "the Ether Sail glides on");

        var touko = com.fatemagecraft.association.Patents.registry(p).patents().get(BroomFlight.TOUKO_TRAVEL);
        h.assertTrue(touko != null && touko.name().equals("Touko Aozaki"), "Touko Travel is Touko's patent");
        BroomFlight.land(p);
        ModMagecraft.TOUKO_TRAVEL.get().perform(p, level, d, 1f);
        h.assertTrue(BroomFlight.flight(p) == null, "no royalty, no anchor");
        p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD));
        ModMagecraft.TOUKO_TRAVEL.get().perform(p, level, d, 1f);
        var f = BroomFlight.flight(p);
        h.assertTrue(f != null && f.mode() == BroomFlight.Mode.ANCHOR, "the anchor is planted");
        h.assertTrue(com.fatemagecraft.association.Patents.count(p) == 0, "and the royalty paid");
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        BroomFlight.tick(p);
        h.assertTrue(p.getDeltaMovement().dot(f.anchor().subtract(p.position())) > 0, "the anchor pulls you toward it");
        BroomFlight.land(p);
        h.succeed();
    }

    private static void goblinNest(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 4.5, 4.5);
        h.assertTrue(!GoblinNest.warded(p), "no ward before the spell");
        h.assertTrue(!GoblinNest.send(p, p, "hello"), "no goblins, no message");
        ModMagecraft.GOBLIN_NEST.get().perform(p, h.getLevel(), ModAttachments.get(p), 1f);
        h.assertTrue(GoblinNest.warded(p), "the goblins nest about the witch");
        h.assertTrue(!GoblinNest.storm(p), "warded, no rain buffets the broom");
        h.assertTrue(GoblinNest.send(p, p, "hello"), "the goblin carries the message");
        h.succeed();
    }
}
