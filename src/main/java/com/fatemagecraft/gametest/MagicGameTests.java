package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.emiya.Avalon;
import com.fatemagecraft.magic.MagicService;
import com.fatemagecraft.magic.Paths;
import com.fatemagecraft.magic.Magicians;
import com.fatemagecraft.magic.TrueMagic;
import com.fatemagecraft.magic.fifth.MagicBlue;
import com.fatemagecraft.magic.first.EtherClumpItem;
import com.fatemagecraft.magic.second.Kaleidoscope;
import com.fatemagecraft.magic.second.KaleidostickItem;
import com.fatemagecraft.registry.ModMagecraft;
import com.fatemagecraft.magic.second.TreasureChestItem;
import com.fatemagecraft.magic.third.HeavensFeel;
import com.fatemagecraft.magus.MagusData;
import net.minecraft.world.effect.MobEffects;
import com.fatemagecraft.mysticcode.KischurJeweledSwordItem;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModItems;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;
import java.util.function.Consumer;

/** In-game tests for the True Magics, each bound to a test_instance JSON. */
public final class MagicGameTests {
    private MagicGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("magic_rules", () -> TestArena.arena(MagicGameTests::rules));
        TESTS.register("magic_jeweled_sword", () -> TestArena.arena(MagicGameTests::jeweledSword));
        TESTS.register("magic_kaleidostick", () -> TestArena.arena(MagicGameTests::kaleidostick));
        TESTS.register("magic_kaleidoscope", () -> TestArena.arena(MagicGameTests::kaleidoscope));
        TESTS.register("magic_blue", () -> TestArena.arena(MagicGameTests::magicBlue));
        TESTS.register("magic_first", () -> TestArena.arena(MagicGameTests::first));
        TESTS.register("magic_paths", () -> TestArena.arena(MagicGameTests::paths));
        TESTS.register("magic_third", () -> TestArena.arena(MagicGameTests::third));
        TESTS.register("magic_third_einzbern", () -> TestArena.arena(MagicGameTests::thirdEinzbern));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** One Magician to a Magic; the Counter Force strikes once; Avalon turns Magic away; heirs inherit. */
    private static void rules(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer aoko = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer heir = MysticCodeGameTests.magus(h, 3.5, 1.5);
        ServerPlayer shirou = MysticCodeGameTests.magus(h, 5.5, 1.5);

        h.assertTrue(MagicService.grant(aoko, TrueMagic.FIFTH), "Aoko becomes the Fifth's Magician");
        h.assertFalse(MagicService.grant(heir, TrueMagic.FIFTH), "one Magician to a Magic");
        h.assertFalse(MagicService.grant(aoko, TrueMagic.SECOND), "one Magic to a Magician");
        h.assertFalse(MagicService.use(heir, TrueMagic.FIFTH, null), "only the Magician can use it");

        float hp = aoko.getHealth();
        h.assertTrue(MagicService.use(aoko, TrueMagic.FIFTH, null), "first use");
        h.assertTrue(aoko.isAlive() && aoko.getHealth() >= 1f && aoko.getHealth() < hp, "the Counter Force strikes but does not kill: " + aoko.getHealth());
        aoko.setHealth(aoko.getMaxHealth());
        h.assertTrue(MagicService.use(aoko, TrueMagic.FIFTH, null) && aoko.getHealth() == aoko.getMaxHealth(), "it strikes only the first time");

        Avalon.seal(shirou);
        h.assertFalse(MagicService.use(aoko, TrueMagic.FIFTH, shirou), "Avalon blocks Magic");

        h.assertTrue(MagicService.nameHeir(aoko, heir), "names an heir");
        MagicService.pass(aoko);
        h.assertTrue(MagicService.magicOf(heir).equals(Optional.of(TrueMagic.FIFTH)), "the heir inherits");
        h.assertTrue(MagicService.magicOf(aoko).isEmpty(), "the dead Magician no longer holds it");
        h.assertFalse(MagicService.magicians(server).of(TrueMagic.FIFTH).orElseThrow().answered(), "the Counter Force will answer the heir too");

        MagicService.pass(heir);
        h.assertTrue(MagicService.magicians(server).of(TrueMagic.FIFTH).isEmpty(), "with no heir it goes back to the Root");
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }

    private static float pulse(GameTestHelper h, ServerPlayer p, ItemStack sword, LivingEntity target) {
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, target.position().add(0, 1, 0));
        float before = target.getHealth();
        sword.getItem().onUseTick(h.getLevel(), p, sword, 72000);
        return before - target.getHealth();
    }

    /** The original outdoes Shirou's projection and never wears; its Magician alone fires the Magic Square. */
    private static void jeweledSword(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 8));
        MagusData d = ModAttachments.get(p);

        float replica = pulse(h, p, new ItemStack(ModItems.JEWELED_SWORD_ZELRETCH.get()), golem);
        golem.setHealth(golem.getMaxHealth());
        d.setCircuitHeat(0);
        ItemStack original = new ItemStack(ModItems.JEWELED_SWORD_KISCHUR.get());
        float real = pulse(h, p, original, golem);
        h.assertTrue(replica > 0 && Math.abs(real - replica * KischurJeweledSwordItem.POWER) < 0.01f, "the original hits harder: " + replica + " vs " + real);
        h.assertTrue(original.getDamageValue() == 0, "the original never wears");
        h.assertTrue(d.circuitHeat() > 0, "a magus who is not its Magician bears the strain");

        golem.setHealth(golem.getMaxHealth());
        p.setShiftKeyDown(true);
        h.assertTrue(Math.abs(pulse(h, p, original, golem) - real) < 0.01f, "only the Second's Magician fires the Magic Square");
        MagicService.grant(p, TrueMagic.SECOND);
        d.setCircuitHeat(0);
        golem.setHealth(golem.getMaxHealth());
        float hp = p.getHealth();
        float square = pulse(h, p, original, golem);
        h.assertTrue(Math.abs(square - replica * KischurJeweledSwordItem.SQUARE_POWER) < 0.01f, "the Magic Square: " + square);
        h.assertTrue(p.getHealth() < hp, "the Counter Force answers the Magic Square");
        h.assertTrue(d.circuitHeat() == 0, "the Magician bears it without strain");
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }

    /** A contract in blood, the Magical Girl's gifts, a shot, coming undone when parted; the Treasure Chest keeps what is put in. */
    private static void kaleidostick(GameTestHelper h) {
        ServerPlayer illya = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer rin = MysticCodeGameTests.magus(h, 3.5, 1.5);
        ItemStack ruby = new ItemStack(ModItems.MAGICAL_RUBY.get());
        var stick = (KaleidostickItem) ruby.getItem();
        float hp = illya.getHealth();
        h.assertTrue(stick.contract(illya, ruby) && illya.getHealth() < hp, "a contract in blood");
        h.assertFalse(stick.contract(rin, ruby), "only the stick ends a contract");

        illya.getInventory().add(ruby);
        MagusData d = ModAttachments.get(illya);
        d.setMana(0);
        KaleidostickItem.tick(illya);
        h.assertTrue(KaleidostickItem.transformed(illya) && illya.getAbilities().mayfly, "a Magical Girl, who flies");
        h.assertTrue(illya.hasEffect(MobEffects.STRENGTH) && illya.hasEffect(MobEffects.RESISTANCE) && illya.hasEffect(MobEffects.REGENERATION), "strength, protection, regeneration");
        h.assertTrue(d.mana() > 0, "mana from parallel worlds");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 8));
        illya.lookAt(EntityAnchorArgument.Anchor.EYES, golem.position().add(0, 1, 0));
        float g = golem.getHealth();
        stick.shot(illya, ruby);
        h.assertTrue(golem.getHealth() < g, "a shot of pure Magical Energy");

        illya.getInventory().clearContent();
        for (int i = 0; i < KaleidostickItem.PARTED_TICKS - 1; i++) KaleidostickItem.tick(illya);
        h.assertTrue(KaleidostickItem.transformed(illya), "the stick may be away 30 seconds");
        KaleidostickItem.tick(illya);
        h.assertFalse(KaleidostickItem.transformed(illya), "then the transformation comes undone");
        // Losing flight is not checked: the mock player always counts as creative, who keeps it.

        ItemStack chest = new ItemStack(ModItems.TREASURE_CHEST.get());
        TreasureChestItem.open(chest).setItem(53, new ItemStack(ModItems.MAGICAL_RUBY.get()));
        h.assertTrue(TreasureChestItem.open(chest).getItem(53).is(ModItems.MAGICAL_RUBY.get()), "the Treasure Chest keeps what is put in it");
        h.assertTrue(TreasureChestItem.open(chest).getContainerSize() == TreasureChestItem.SIZE, "six rows");
        h.succeed();
    }

    /** The Second's Magician crosses to the mirror world and back for jewels, and visits the Observation Room. */
    private static void kaleidoscope(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer zelretch = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer other = MysticCodeGameTests.magus(h, 3.5, 1.5);
        h.assertFalse(Kaleidoscope.observe(other), "the room is hard to enter");
        MagicService.grant(zelretch, TrueMagic.SECOND);
        h.assertTrue(ModAttachments.get(zelretch).knows(ModMagecraft.PARALLEL_TRANSFER.getId())
                && ModAttachments.get(zelretch).knows(ModMagecraft.OBSERVATION_ROOM.getId()), "the Magic brings its workings");

        h.assertFalse(Kaleidoscope.transfer(zelretch), "no jewels, no body in the other world");
        zelretch.getInventory().add(new ItemStack(ModItems.RUBY.get(), Kaleidoscope.JEWELS));
        // The game-test world has only the vanilla dimensions, so the crossing itself is checked in play;
        // here, with no mirror world to go to, nothing is spent.
        h.assertFalse(Kaleidoscope.transfer(zelretch), "no mirror world in the test server");
        h.assertTrue(zelretch.getInventory().countItem(ModItems.RUBY.get()) == Kaleidoscope.JEWELS, "and no jewels spent");

        BlockPos c = h.absolutePos(new BlockPos(1, Kaleidoscope.RADIUS + 2, 12));
        Kaleidoscope.build(h.getLevel(), c);
        h.assertTrue(h.getLevel().getBlockState(c).is(net.minecraft.world.level.block.Blocks.DARK_OAK_STAIRS), "the floating chair");
        int stars = 0, black = 0;
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-Kaleidoscope.RADIUS, -Kaleidoscope.RADIUS, -Kaleidoscope.RADIUS), c.offset(Kaleidoscope.RADIUS, Kaleidoscope.RADIUS, Kaleidoscope.RADIUS))) {
            var st = h.getLevel().getBlockState(pos);
            if (st.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN)) stars++;
            if (st.is(net.minecraft.world.level.block.Blocks.CONCRETE.black())) black++;
        }
        h.assertTrue(black > 500 && stars > 10 && stars < black / 10, "a jet-black sphere dotted with stars: " + black + " black, " + stars + " stars");
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }

    /** Aoko's bullets, Redshift on borrowed time, and the Retrograde Canal returning a player as they were. */
    private static void magicBlue(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer aoko = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer touko = MysticCodeGameTests.magus(h, 12.5, 1.5);
        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 8));
        var snap = ModMagecraft.BULLET_SNAP.get();

        touko.lookAt(EntityAnchorArgument.Anchor.EYES, golem.position().add(0, 1, 0));
        snap.perform(touko, h.getLevel(), ModAttachments.get(touko), 1f);
        h.assertTrue(golem.getHealth() == golem.getMaxHealth(), "only Aoko's circuits fire magic bullets");

        MagicService.grant(aoko, TrueMagic.FIFTH);
        h.assertTrue(ModAttachments.get(aoko).knows(ModMagecraft.RETROGRADE_CANAL.getId()), "the Magic brings its workings");
        aoko.lookAt(EntityAnchorArgument.Anchor.EYES, golem.position().add(0, 1, 0));
        snap.perform(aoko, h.getLevel(), ModAttachments.get(aoko), 1f);
        float one = golem.getMaxHealth() - golem.getHealth();
        h.assertTrue(one > 0, "Snap");

        aoko.setExperienceLevels(0);
        h.assertFalse(MagicBlue.enterRedshift(aoko), "no time to borrow");
        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(3, 1, 3));
        h.assertTrue(MagicBlue.enterRedshift(aoko) && MagicBlue.redshift(aoko), "Redshift on borrowed time");
        h.assertTrue(villager.hasEffect(MobEffects.NAUSEA), "the lender's memories are jumbled");
        golem.setHealth(golem.getMaxHealth());
        snap.perform(aoko, h.getLevel(), ModAttachments.get(aoko), 1f);
        h.assertTrue(Math.abs(golem.getMaxHealth() - golem.getHealth() - one * 2) < 0.01f, "the future self fires twice as hard");

        var before = aoko.position();
        aoko.setHealth(aoko.getMaxHealth());
        MagicBlue.remember(aoko);
        aoko.teleportTo(before.x + 6, before.y, before.z);
        aoko.setHealth(4f);
        h.assertTrue(MagicBlue.retrograde(aoko, aoko), "the Retrograde Canal");
        h.assertTrue(aoko.position().distanceTo(before) < 0.01 && aoko.getHealth() == aoko.getMaxHealth(), "returned as she was: " + aoko.position() + " " + aoko.getHealth());

        Avalon.seal(touko);
        MagicBlue.remember(touko);
        h.assertFalse(MagicBlue.retrograde(aoko, touko), "Avalon turns it away");
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }

    /** The First's Magician makes Ether Clumps from nothing and gives them matter; for anyone else they stay clay. */
    private static void first(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer yumina = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer other = MysticCodeGameTests.magus(h, 3.5, 1.5);
        h.assertFalse(EtherClumpItem.deny(other), "only the First's Magician");
        MagicService.grant(yumina, TrueMagic.FIRST);
        h.assertTrue(ModAttachments.get(yumina).knows(ModMagecraft.DENIAL_OF_NOTHINGNESS.getId()), "the Magic brings its working");
        h.assertTrue(EtherClumpItem.deny(yumina), "Denial of Nothingness");
        h.assertTrue(yumina.getInventory().countItem(ModItems.ETHER_CLUMP.get()) == EtherClumpItem.MADE, "clumps out of nothing");

        BlockPos stone = new BlockPos(1, 1, 5), chest = new BlockPos(2, 1, 5);
        h.setBlock(stone, net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST);
        ItemStack clump = new ItemStack(ModItems.ETHER_CLUMP.get(), 2);
        h.assertFalse(EtherClumpItem.materialize(other, h.getLevel(), h.absolutePos(stone), clump), "for others it stays clay");
        MagusData d = ModAttachments.get(yumina);
        d.setMana(d.manaCapacity());
        h.assertTrue(EtherClumpItem.materialize(yumina, h.getLevel(), h.absolutePos(stone), clump), "matter where there was nothing");
        h.assertTrue(clump.getCount() == 1 && yumina.getInventory().countItem(net.minecraft.world.item.Items.STONE) == 1, "a clump became stone");
        h.assertTrue(d.mana() < d.manaCapacity(), "it costs mana");
        h.assertFalse(EtherClumpItem.materialize(yumina, h.getLevel(), h.absolutePos(chest), clump), "nothing that holds contents");
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }

    /** The Aozaki path through a duel, Zelretch's assignment, the Root ritual, and clumps from broken chants. */
    private static void paths(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = h.getLevel();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);

        ServerPlayer aoko = MysticCodeGameTests.magus(h, 8.5, 1.5);
        ServerPlayer touko = MysticCodeGameTests.magus(h, 10.5, 1.5);
        h.assertFalse(Paths.duelWon(aoko, touko), "no Testament, no path");
        aoko.getInventory().add(new ItemStack(ModItems.AOZAKI_TESTAMENT.get()));
        h.assertTrue(Paths.duelWon(aoko, touko) && MagicService.magicOf(aoko).equals(Optional.of(TrueMagic.FIFTH)), "the Aozaki path opens in a duel");
        h.assertTrue(aoko.getInventory().countItem(ModItems.AOZAKI_TESTAMENT.get()) == 0, "the Testament is spent");
        h.assertTrue(MagicService.magicians(server).of(TrueMagic.FIFTH).orElseThrow().answered(), "the Counter Force answers at once");

        ServerPlayer rin = MysticCodeGameTests.magus(h, 12.5, 1.5);
        for (int i = 0; i < Paths.ASSIGNMENT_PULSES; i++) Paths.assignmentPulse(rin);
        h.assertTrue(MagicService.magicOf(rin).isEmpty(), "the sword alone teaches nothing");
        rin.getInventory().add(new ItemStack(ModItems.JEWELED_SWORD_BLUEPRINTS.get()));
        for (int i = 0; i < Paths.ASSIGNMENT_PULSES; i++) Paths.assignmentPulse(rin);
        h.assertTrue(MagicService.magicOf(rin).equals(Optional.of(TrueMagic.SECOND)), "Zelretch's assignment completed");
        h.assertTrue(rin.getInventory().countItem(ModItems.JEWELED_SWORD_KISCHUR.get()) == 1, "and the original sword");

        ServerPlayer seeker = MysticCodeGameTests.magus(h, 1.5, 1.5);
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get().defaultBlockState());
        var be = (com.fatemagecraft.field.BoundedFieldBlockEntity) level.getBlockEntity(h.absolutePos(at));
        be.claim(seeker);
        for (int i = 0; i < com.fatemagecraft.field.FieldAnchor.RITUAL_SECONDS; i++) be.second(level);
        BlockPos circle = h.absolutePos(at);
        h.assertTrue(Paths.rootRitual(seeker, circle, true).isEmpty(), "below Brand rank");
        seeker.setData(ModAttachments.ASSOCIATION, com.fatemagecraft.association.Admission.state(seeker).withRank(com.fatemagecraft.association.MagusRank.BRAND));
        h.assertTrue(Paths.rootRitual(seeker, circle, true).isEmpty(), "no offering");
        BlockPos[] spots = {new BlockPos(3, 1, 1), new BlockPos(1, 1, 3)};
        ItemStack[] offering = {new ItemStack(ModItems.RUBY.get(), Paths.GEMS), new ItemStack(ModItems.ETHER_CLUMP.get(), Paths.CLUMPS)};
        for (int i = 0; i < 2; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]))).setItem(offering[i]);
        }
        var reached = Paths.rootRitual(seeker, circle, true);
        h.assertTrue(reached.isPresent() && reached.get() != TrueMagic.THIRD && reached.get() != TrueMagic.FIFTH && reached.get() != TrueMagic.SECOND,
                "a Magic no one holds (not the Third): " + reached);
        h.assertTrue(((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[0]))).item().isEmpty(), "the offering is spent");

        int clumps = 0;
        for (int i = 0; i < 60; i++) { Paths.chantBroken(touko); }
        clumps = touko.getInventory().countItem(ModItems.ETHER_CLUMP.get());
        h.assertTrue(clumps > 0 && clumps < 60, "broken chants sometimes set into Ether Clumps: " + clumps);
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }

    /** A War with one seat left standing, {@code winner}'s; ends it with the Grail clean or tainted. */
    static void winWar(GameTestHelper h, ServerPlayer winner, boolean tainted) {
        var level = h.getLevel();
        var overworld = level.getServer().overworld();
        overworld.getGameRules().set(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get(), tainted, level.getServer());
        var seat = new com.fatemagecraft.grail.HolyGrailWar.Seat(com.fatemagecraft.grail.ServantClass.SABER, Optional.of(winner.getUUID()), true, false, false);
        overworld.setData(ModAttachments.GRAIL_WAR, new com.fatemagecraft.grail.HolyGrailWar.State(com.fatemagecraft.grail.HolyGrailWar.Phase.UNDERWAY,
                java.util.List.of(seat), h.absolutePos(new BlockPos(8, 1, 8)), 8, 6, 0, Optional.empty()));
        com.fatemagecraft.grail.HolyGrailWar.end(level);
    }

    /** A real death, through the event: true if something kept the player alive. */
    static boolean dies(ServerPlayer p) {
        return net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p, p.level().damageSources().generic())).isCanceled();
    }

    /**
     * The Third Magic (Grail War step 15): a clean Grail grants it to its winner; the Dress of Heaven keeps Od and Mana
     * full (the Counter Force answers the first working); the soul outlives the body with all it had; a departed soul
     * is placed into a Puppet Body; Avalon turns that away.
     */
    private static void third(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var overworld = server.overworld();
        boolean was = overworld.getGameRules().get(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get());
        overworld.setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer illya = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer shirou = MysticCodeGameTests.magus(h, 3.5, 1.5);
        h.assertFalse(HeavensFeel.dress(illya), "only the Third's Magician");

        winWar(h, illya, false);
        h.assertTrue(MagicService.magicOf(illya).equals(Optional.of(TrueMagic.THIRD)) && !HeavensFeel.twisted(illya), "a clean Grail grants Heaven's Feel");
        h.assertTrue(ModAttachments.get(illya).knows(ModMagecraft.DRESS_OF_HEAVEN.getId())
                && ModAttachments.get(illya).knows(ModMagecraft.SOUL_MATERIALIZATION.getId()), "and its workings");

        // (c) the inexhaustible store, in the Dress of Heaven
        MagusData d = ModAttachments.get(illya);
        d.setOd(0);
        d.setMana(0);
        float hp = illya.getHealth();
        h.assertTrue(HeavensFeel.dress(illya) && HeavensFeel.dressed(illya), "the Dress of Heaven");
        h.assertTrue(MagicService.magicians(server).of(TrueMagic.THIRD).orElseThrow().answered() && illya.getHealth() < hp, "the Counter Force answers");
        h.assertTrue(d.od() == d.odMax() && d.mana() == d.manaCapacity(), "Od and Mana stand full");
        d.setOd(0);
        d.setMana(0);
        HeavensFeel.pulse(illya);
        h.assertTrue(d.od() == d.odMax() && d.mana() == d.manaCapacity(), "without end, every second");
        h.assertTrue(HeavensFeel.dress(illya) && !HeavensFeel.dressed(illya), "set aside");

        // (a) the soul outlives the body
        illya.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
        illya.setExperienceLevels(12);
        illya.setHealth(1f);
        h.assertTrue(dies(illya), "death does not take the Magician");
        h.assertTrue(illya.getHealth() == illya.getMaxHealth() && illya.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3
                && illya.experienceLevel == 12 && HeavensFeel.isMagician(illya), "made again with all she had");
        h.assertFalse(HeavensFeel.outlive(illya, level.damageSources().genericKill()), "but not past the void or /kill");

        // (b) a soul into a new body
        shirou.setExperienceLevels(9);
        HeavensFeel.departed(shirou, shirou);
        shirou.setExperienceLevels(0);
        h.assertFalse(HeavensFeel.materialize(illya), "no vessel");
        BlockPos body = new BlockPos(1, 1, 5);
        h.setBlock(body, com.fatemagecraft.registry.ModBlocks.PUPPET_BODY.get());
        h.assertTrue(HeavensFeel.materialize(illya), "Shirou's soul into Touko's puppet");
        h.assertTrue(shirou.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(body))) < 0.6
                && shirou.experienceLevel == 9, "he stands in the body, his levels back: " + shirou.position());
        h.assertTrue(level.getBlockState(h.absolutePos(body)).isAir(), "the puppet is his now");

        // Avalon blocks it
        h.setBlock(body, com.fatemagecraft.registry.ModBlocks.PUPPET_BODY.get());
        HeavensFeel.departed(shirou, shirou);
        Avalon.seal(shirou);
        h.assertFalse(HeavensFeel.materialize(illya), "Avalon turns the Magic away");
        h.assertFalse(level.getBlockState(h.absolutePos(body)).isAir(), "the vessel is untouched");

        h.setBlock(body, net.minecraft.world.level.block.Blocks.AIR);
        overworld.getGameRules().set(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get(), was, server);
        overworld.setData(ModAttachments.GRAIL_WAR, com.fatemagecraft.grail.HolyGrailWar.State.NONE);
        overworld.setData(ModAttachments.GRAIL_SPELLS, com.fatemagecraft.grail.GrailSpells.NONE);
        overworld.setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }

    /**
     * The Einzbern way: an Einzbern homunculus takes in the souls of Servants that fall near it; with seven, by its
     * maker's consecrated ritual circle, the rite at full Od and Mana grants the Third and uses the vessel up.
     */
    private static void thirdEinzbern(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        ServerPlayer acht = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var hom = h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.HOMUNCULUS.get(), new BlockPos(3, 1, 3));
        hom.born(acht, com.fatemagecraft.alchemy.Homunculus.Design.MAID, true);
        hom.setNoGravity(true);

        // a Servant returns to the Throne beside it: its soul goes into the Lesser Grail
        ServerPlayer master = MysticCodeGameTests.magus(h, 5.5, 1.5);
        com.fatemagecraft.grail.Servants.contract(master, com.fatemagecraft.grail.ServantKind.ARTORIA);
        var saber = com.fatemagecraft.grail.Servants.body(master);
        saber.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 1, 3.5)));
        saber.lives = 0;
        saber.kill(level);
        h.assertTrue(hom.souls() == 1, "a fallen Servant's soul in the Lesser Grail: " + hom.souls());

        h.assertFalse(HeavensFeel.einzbernRite(acht, hom), "one soul is not enough");
        hom.setSouls(HeavensFeel.LESSER_GRAIL_SOULS);
        h.assertFalse(HeavensFeel.einzbernRite(acht, hom), "no ritual circle");
        BlockPos at = new BlockPos(1, 1, 1);   // under Acht: its owner stands in it to consecrate it
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get().defaultBlockState());
        var be = (com.fatemagecraft.field.BoundedFieldBlockEntity) level.getBlockEntity(h.absolutePos(at));
        be.claim(acht);
        for (int i = 0; i < com.fatemagecraft.field.FieldAnchor.RITUAL_SECONDS; i++) be.second(level);
        h.assertFalse(HeavensFeel.einzbernRite(acht, hom), "below Brand rank");
        acht.setData(ModAttachments.ASSOCIATION, com.fatemagecraft.association.Admission.state(acht).withRank(com.fatemagecraft.association.MagusRank.BRAND));
        MagusData d = ModAttachments.get(acht);
        d.setOd(0);
        h.assertFalse(HeavensFeel.einzbernRite(acht, hom), "not at full Od and Mana");
        d.setOd(d.odMax());
        d.setMana(d.manaCapacity());
        h.assertTrue(HeavensFeel.einzbernRite(acht, hom), "the Einzbern rite");
        h.assertTrue(MagicService.magicOf(acht).equals(Optional.of(TrueMagic.THIRD)), "the Einzbern regain the Third");
        h.assertTrue(d.od() < d.odMax() && !hom.isAlive(), "all spent, the vessel used up");
        h.assertTrue(MagicService.magicians(server).of(TrueMagic.THIRD).orElseThrow().answered(), "the Counter Force answers at once");

        h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        server.overworld().setData(ModAttachments.MAGICIANS, Magicians.NONE);
        h.succeed();
    }
}
