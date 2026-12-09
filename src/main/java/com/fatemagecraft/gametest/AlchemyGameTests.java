package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.alchemy.Homunculus;
import com.fatemagecraft.alchemy.HomunculusTankBlockEntity;
import com.fatemagecraft.alchemy.ProjectionMachineItem;
import com.fatemagecraft.alchemy.PuppetBody;
import com.fatemagecraft.alchemy.Puppetry;
import com.fatemagecraft.eye.EyeBond;
import com.fatemagecraft.eye.EyeService;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.familiar.FamiliarService;
import com.fatemagecraft.registry.ModDataComponents;
import com.fatemagecraft.jewel.GemItem;
import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.craft.AtlasCrafts;
import com.fatemagecraft.magecraft.craft.Transmutation;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModBlocks;
import com.fatemagecraft.registry.ModItems;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for alchemy and puppetry, each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class AlchemyGameTests {
    private AlchemyGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("alchemy_transmutation", () -> TestArena.arena(AlchemyGameTests::transmutation));
        TESTS.register("alchemy_transmute_states", () -> TestArena.arena(AlchemyGameTests::states));
        TESTS.register("alchemy_homunculus_tank", () -> TestArena.arena(AlchemyGameTests::homunculusTank));
        TESTS.register("alchemy_homunculus_einzbern", () -> TestArena.arena(AlchemyGameTests::homunculusEinzbern));
        TESTS.register("atlas_thought_acceleration", () -> TestArena.arena(AlchemyGameTests::thoughtAcceleration));
        TESTS.register("atlas_memory_partition", () -> TestArena.arena(AlchemyGameTests::memoryPartition));
        TESTS.register("puppetry_bench", () -> TestArena.arena(AlchemyGameTests::puppetBench));
        TESTS.register("puppetry_release", () -> TestArena.arena(AlchemyGameTests::puppetRelease));
        TESTS.register("puppetry_eye_automaton", () -> TestArena.arena(AlchemyGameTests::eyeAutomaton));
        TESTS.register("puppetry_body", () -> TestArena.arena(AlchemyGameTests::puppetBody));
        TESTS.register("puppetry_projection_machine", () -> TestArena.arena(AlchemyGameTests::projectionMachine));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    private static void transmutation(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        Transmutation t = ModMagecraft.TRANSMUTATION.get();
        var level = h.getLevel();

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 9));
        float gold = t.castCost(new CastContext.Preview(p, d, AriaTier.SINGLE_ACTION));
        h.assertTrue(gold > Transmutation.BASE_COST, "base to noble is priced by the batch");
        t.perform(p, level, d, 1f);
        h.assertTrue(count(p, Items.GOLD_INGOT) == 2 && p.getMainHandItem().getCount() == 1, "eight iron become two gold; one is left over");

        t.perform(p, level, d, 1f);
        h.assertTrue(p.getMainHandItem().getCount() == 1 && count(p, Items.GOLD_INGOT) == 2, "one ingot is too little to exchange");

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CINNABAR.get(), 3));
        t.perform(p, level, d, 1f);
        h.assertTrue(count(p, ModItems.MERCURY.get()) == 3, "cinnabar gives up its mercury");

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 4));
        t.perform(p, level, d, 1f);
        h.assertTrue(p.getMainHandItem().getCount() == 4, "alchemy knows no transmutation for dirt");

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 1));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.RUBY.get()));
        p.setShiftKeyDown(true);
        t.perform(p, level, d, 1f);
        float od = GemItem.charge(p.getOffhandItem()).storedOd();
        h.assertTrue(p.getMainHandItem().isEmpty() && Math.abs(od - 40f * Transmutation.EXCHANGE_LOSS) < 0.01f,
                "a diamond becomes half its worth in prana (" + od + ")");
        h.succeed();
    }

    private static void states(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        Transmutation t = ModMagecraft.TRANSMUTATION.get();
        BlockPos rel = new BlockPos(1, 1, 4);
        BlockPos abs = h.absolutePos(rel);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        look(p, Vec3.atCenterOf(abs));

        h.getLevel().setBlockAndUpdate(abs, Blocks.ICE.defaultBlockState());
        t.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(h.getLevel().getBlockState(abs).is(Blocks.WATER), "ice melts");
        t.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(h.getLevel().getBlockState(abs).isAir(), "water boils away");

        h.getLevel().setBlockAndUpdate(abs, Blocks.STONE.defaultBlockState());
        t.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(h.getLevel().getBlockState(abs).is(Blocks.LAVA), "stone melts");
        t.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(h.getLevel().getBlockState(abs).is(Blocks.OBSIDIAN), "molten rock sets");
        h.getLevel().setBlockAndUpdate(abs, Blocks.AIR.defaultBlockState());
        h.succeed();
    }

    /** A tank filled and grown to term at {@code rel}, designed as {@code design}. */
    private static HomunculusTankBlockEntity grownTank(GameTestHelper h, ServerPlayer p, BlockPos rel, Homunculus.Design design) {
        h.setBlock(rel, ModBlocks.HOMUNCULUS_TANK.get());
        HomunculusTankBlockEntity tank = (HomunculusTankBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        tank.claim(p);
        while (tank.design() != design) tank.inspect(p);
        h.assertFalse(tank.insert(p, new ItemStack(Items.DIRT)), "dirt is no ingredient");
        for (int i = 0; i < HomunculusTankBlockEntity.GOLD; i++) tank.insert(p, new ItemStack(Items.GOLD_INGOT));
        h.assertFalse(tank.growing(), "gold alone grows nothing");
        tank.insert(p, new ItemStack(ModItems.BLOOD_VIAL.get()));
        tank.insert(p, new ItemStack(ModItems.SPIRITS.get()));
        h.assertTrue(tank.growing(), "with blood and spirits the homunculus begins to grow");
        h.assertTrue(tank.decant(h.getLevel()) == null, "not before its time");
        tank.setGrowth(HomunculusTankBlockEntity.GROW);
        return tank;
    }

    private static void homunculusTank(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        HomunculusTankBlockEntity tank = grownTank(h, p, new BlockPos(3, 1, 3), Homunculus.Design.BATTERY);
        Homunculus hom = tank.decant(h.getLevel());
        h.assertTrue(hom != null && hom.isOwnedBy(p) && hom.design() == Homunculus.Design.BATTERY, "a battery homunculus is born to its maker");
        h.assertFalse(hom.einzbern(), "grown outside a Workshop it is mass-made");
        h.assertTrue(hom.lifeLeft() > 0 && hom.lifeLeft() <= Homunculus.MASS_LIFESPAN, "and its life is short");
        h.assertFalse(tank.growing(), "the tank is empty again");
        hom.snapTo(p.getX() + 1, p.getY(), p.getZ(), 0, 0);
        d.setOd(0);
        h.assertTrue(hom.feed(h.getLevel()) && d.od() == Homunculus.FEED, "it pours prana into its maker");
        hom.setLifeLeft(3);
        h.succeedWhen(() -> h.assertTrue(hom.isRemoved(), "its lifespan runs out"));
    }

    private static void homunculusEinzbern(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        BlockPos core = new BlockPos(6, 1, 6);
        h.setBlock(core, ModBlocks.WORKSHOP_CORE.get());
        var ws = (com.fatemagecraft.field.WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(core));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(p, ws);
            HomunculusTankBlockEntity tank = grownTank(h, p, new BlockPos(3, 1, 3), Homunculus.Design.MAID);
            Homunculus hom = tank.decant(h.getLevel());
            h.assertTrue(hom != null && hom.einzbern(), "grown in its maker's Workshop it is of Einzbern grade");
            h.assertTrue(hom.getMainHandItem().is(Items.IRON_AXE), "a maid bears arms");
            h.assertTrue(hom.lifeLeft() == -1 || hom.defect() == Homunculus.Defect.SHORT_LIFESPAN, "and lives on unless short-lived by defect");
        }).thenSucceed();
    }

    private static void thoughtAcceleration(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var z = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(3, 1, 1));
        ModMagecraft.THOUGHT_ACCELERATION.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(p.hasEffect(com.fatemagecraft.registry.ModEffects.THOUGHT_ACCELERATION), "the magus foresees");
        float hp = p.getHealth();
        p.hurtServer(h.getLevel(), p.damageSources().mobAttack(z), 5f);
        h.assertTrue(p.getHealth() == hp, "a foreseen blow is sidestepped");
        h.assertFalse(p.hasEffect(com.fatemagecraft.registry.ModEffects.THOUGHT_ACCELERATION), "one blow foreseen at mystery 1");
        h.assertFalse(AtlasCrafts.sidestep(p, p.damageSources().mobAttack(z)), "the next is not");
        ModMagecraft.THOUGHT_ACCELERATION.get().perform(p, h.getLevel(), d, 1f);
        h.assertFalse(AtlasCrafts.sidestep(p, p.damageSources().magic()), "nor is magic dodged by reading a body");
        h.assertTrue(com.fatemagecraft.lineage.GrimoireItem.content(com.fatemagecraft.association.HereticMagus.atlasText(true)).craft()
                .equals(ModMagecraft.MEMORY_PARTITION.getId()), "a renegade's Atlas text teaches partition");
        h.succeed();
    }

    private static void memoryPartition(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var reinforcement = ModMagecraft.REINFORCEMENT.get();
        d.learn(reinforcement.id());
        ModMagecraft.MEMORY_PARTITION.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(AtlasCrafts.partitioned(p) && AtlasCrafts.rooms(p) == AtlasCrafts.FIRST_ROOMS, "two rooms to begin with");

        h.assertTrue(com.fatemagecraft.magecraft.AriaChant.start(p, reinforcement, AriaTier.SINGLE_ACTION), "a chant begins");
        com.fatemagecraft.magecraft.AriaChant.onHurt(p, 5f);
        h.assertTrue(d.isChanting(), "a blow does not break it: another room holds the formula");
        com.fatemagecraft.magecraft.AriaChant.cancel(p, d, "message.fatemagecraft.chant_cancelled");

        AtlasCrafts.keep(p, reinforcement.id(), AriaTier.SINGLE_ACTION);
        AtlasCrafts.keep(p, reinforcement.id(), AriaTier.SINGLE_ACTION);
        h.assertTrue(AtlasCrafts.heldCount(p) == 1, "with two rooms, one formula is kept");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        com.fatemagecraft.magecraft.AriaChant.toggle(p);
        h.assertTrue(AtlasCrafts.heldCount(p) == 0 && p.hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH),
                "the chant key releases it with no aria");
        h.assertFalse(d.isChanting(), "and starts no new chant");

        AtlasCrafts.practise(p, AtlasCrafts.PRACTICE_PER_ROOM * 20);
        h.assertTrue(AtlasCrafts.rooms(p) == AtlasCrafts.MAX_ROOMS, "practice reaches Sion's seven, no more");
        h.succeed();
    }

    private static void look(ServerPlayer p, Vec3 at) {
        Vec3 d = at.subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private static void puppetBench(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        BlockPos bench = h.absolutePos(new BlockPos(1, 1, 3));
        p.getInventory().clearContent();
        d.setOd(50);
        h.assertFalse(Puppetry.build(p, ItemStack.EMPTY, bench), "no parts, no puppet");

        p.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
        p.getInventory().add(new ItemStack(Items.STRING, 2));
        p.getInventory().add(new ItemStack(Items.IRON_INGOT, 3));
        h.assertTrue(Puppetry.build(p, ItemStack.EMPTY, bench), "an empty hand builds a combat puppet");
        h.assertTrue(count(p, ModItems.COMBAT_PUPPET.get()) == 1 && count(p, Items.OAK_PLANKS) == 0 && count(p, Items.IRON_INGOT) == 2,
                "its parts are used up");
        h.assertTrue(Math.abs(d.od() - 40) < 0.01, "and some Od");

        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RUBY.get(), 2));
        p.getInventory().add(new ItemStack(Items.COPPER_INGOT, 4));
        h.assertTrue(Puppetry.build(p, p.getMainHandItem(), bench), "a ruby held out builds a brass bird");
        h.assertTrue(count(p, ModItems.BRASS_BIRD.get()) == 1 && count(p, ModItems.RUBY.get()) == 0, "its ruby eyes are used");

        p.setItemInHand(InteractionHand.MAIN_HAND, EyeService.eyeItem(MysticEyeType.PRECOGNITION, EyeBond.NONE));
        h.assertFalse(Puppetry.build(p, p.getMainHandItem(), bench), "a receptive eye would do nothing in a doll");

        p.setItemInHand(InteractionHand.MAIN_HAND, EyeService.eyeItem(MysticEyeType.BINDING, EyeBond.NONE));
        p.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
        p.getInventory().add(new ItemStack(Items.STRING, 2));
        h.assertTrue(Puppetry.build(p, p.getMainHandItem(), bench), "a Mystic Eye held out builds an eye automaton");
        h.assertTrue(count(p, ModItems.MYSTIC_EYES.get(MysticEyeType.BINDING).get()) == 0, "the eye goes into the doll");
        ItemStack automaton = ItemStack.EMPTY;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).is(ModItems.EYE_AUTOMATON.get())) automaton = p.getInventory().getItem(i);
        h.assertTrue(automaton.get(ModDataComponents.AUTOMATON_EYE.get()) == MysticEyeType.BINDING, "and is remembered on the puppet");
        h.succeed();
    }

    private static void puppetRelease(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        p.getInventory().clearContent();
        ItemStack dolls = new ItemStack(ModItems.COMBAT_PUPPET.get(), Puppetry.MAX_PUPPETS + 1);
        for (int i = 0; i < Puppetry.MAX_PUPPETS; i++) h.assertTrue(Puppetry.release(p, dolls, FamiliarKind.COMBAT_PUPPET), "puppets are set down");
        h.assertFalse(Puppetry.release(p, dolls, FamiliarKind.COMBAT_PUPPET), "no more than " + Puppetry.MAX_PUPPETS + " at once");
        h.assertTrue(FamiliarService.familiars(p, FamiliarKind.COMBAT_PUPPET).size() == Puppetry.MAX_PUPPETS, "each one a familiar");

        FamiliarService.dismissAll(p);
        h.assertTrue(count(p, ModItems.COMBAT_PUPPET.get()) == Puppetry.MAX_PUPPETS, "dismissed, they are dolls again");

        ItemStack bird = Puppetry.item(FamiliarKind.BRASS_BIRD, null);
        h.assertTrue(Puppetry.release(p, bird, FamiliarKind.BRASS_BIRD), "the brass bird takes off");
        var eyes = FamiliarService.nextSenses(p, -1);
        h.assertTrue(eyes instanceof FamiliarEntity f && f.kind() == FamiliarKind.BRASS_BIRD, "its master can share its senses");
        h.succeed();
    }

    private static void eyeAutomaton(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        h.assertTrue(Puppetry.release(p, Puppetry.item(FamiliarKind.EYE_AUTOMATON, MysticEyeType.BINDING), FamiliarKind.EYE_AUTOMATON),
                "the eye automaton is set down");
        FamiliarEntity a = FamiliarService.familiars(p, FamiliarKind.EYE_AUTOMATON).getFirst();
        h.assertTrue(Puppetry.eyeOf(a) == MysticEyeType.BINDING, "with its eye in it");
        var z = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(4, 1, 1));
        Puppetry.gaze(level, a, z);
        h.assertTrue(z.hasEffect(com.fatemagecraft.registry.ModEffects.BOUND), "its gaze binds the foe");

        a.hurtServer(level, level.damageSources().generic(), 1000f);
        h.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, a.getBoundingBox().inflate(3),
                e -> e.getItem().getItem() instanceof com.fatemagecraft.eye.MysticEyeItem).isEmpty(), "broken, it leaves its eye behind");
        h.succeed();
    }

    private static void puppetBody(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var level = h.getLevel();
        p.getInventory().clearContent();
        d.setOd(100);
        p.setItemInHand(InteractionHand.MAIN_HAND, com.fatemagecraft.material.BloodVialItem.of(5));
        p.getInventory().add(new ItemStack(Items.CLAY_BALL, 8));
        p.getInventory().add(new ItemStack(Items.GOLD_INGOT, 2));
        p.getInventory().add(new ItemStack(Items.DIAMOND, 1));
        h.assertTrue(Puppetry.build(p, p.getMainHandItem(), h.absolutePos(new BlockPos(1, 1, 3))), "a Blood Vial held out builds a puppet body");
        ItemStack body = ItemStack.EMPTY;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).is(ModItems.PUPPET_BODY.get())) body = p.getInventory().getItem(i);
        h.assertTrue(p.getUUID().equals(body.get(ModDataComponents.PUPPET_OWNER.get())), "made in its maker's image");

        BlockPos at = h.absolutePos(new BlockPos(1, 1, 5));
        level.setBlockAndUpdate(at, ModBlocks.PUPPET_BODY.get().defaultBlockState());
        PuppetBody.register(p, level, at);
        p.setExperienceLevels(100);
        d.setOd(100);
        p.hurtServer(level, level.damageSources().generic(), 1000f);
        h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "the magus wakes instead of dying");
        h.assertTrue(p.blockPosition().equals(at) && level.getBlockState(at).isAir(), "in the body, which is used up");
        h.assertTrue(p.experienceLevel == 100, "close by, almost nothing is forgotten");

        level.setBlockAndUpdate(at, ModBlocks.PUPPET_BODY.get().defaultBlockState());
        PuppetBody.register(p, level, at);
        Vec3 far = Vec3.atBottomCenterOf(at).add(PuppetBody.BLANK_DISTANCE / 2, 0, 0);
        p.snapTo(far.x, far.y, far.z, 0, 0);
        p.damageCooldownTime = 0;   // the first blow's immunity window
        p.hurtServer(level, level.damageSources().generic(), 1000f);
        h.assertTrue(p.isAlive() && p.experienceLevel == 50 && Math.abs(d.od() - 50) < 1, "far away, half is a blank");
        h.assertFalse(PuppetBody.hasBody(p), "one body, used once");
        h.succeed();
    }

    private static void projectionMachine(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        p.getInventory().clearContent();
        ItemStack bag = new ItemStack(ModItems.PROJECTION_MACHINE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, bag);
        FamiliarEntity cat = ProjectionMachineItem.project(p);
        h.assertTrue(cat.kind() == FamiliarKind.ETHER_CAT, "the case projects the cat");

        cat.hurtServer(level, level.damageSources().generic(), 10f);
        h.assertTrue(cat.isAlive() && cat.getHealth() == cat.getMaxHealth() && bag.getDamageValue() == 10, "the blow wears the case, not the cat");

        cat.setCatMode(ProjectionMachineItem.Mode.SPOIL);
        p.setHealth(10);
        ProjectionMachineItem.tickCat(level, cat, p);
        h.assertTrue(p.getHealth() == 10 + ProjectionMachineItem.HEAL, "in Spoil it envelops and heals its master");

        bag.setDamageValue(bag.getMaxDamage() - 1);
        cat.hurtServer(level, level.damageSources().generic(), 5f);
        h.assertTrue(cat.isRemoved() && p.getMainHandItem().isEmpty(), "when the case breaks, the cat is gone");
        h.succeed();
    }
}
