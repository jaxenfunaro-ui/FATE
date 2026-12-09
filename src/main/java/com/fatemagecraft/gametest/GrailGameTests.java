package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.grail.CommandSpells;
import com.fatemagecraft.grail.GrailSpells;
import com.fatemagecraft.grail.ServantEntity;
import com.fatemagecraft.grail.ServantKind;
import com.fatemagecraft.grail.Servants;
import com.fatemagecraft.grail.Summoning;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for the Holy Grail War, each bound to a test_instance JSON. */
public final class GrailGameTests {
    private GrailGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("grail_command_spells", () -> TestArena.arena(GrailGameTests::commandSpells));
        TESTS.register("grail_servant_contract", () -> TestArena.arena(GrailGameTests::servantContract));
        TESTS.register("grail_summoning", () -> TestArena.arena(GrailGameTests::summoning));
        TESTS.register("grail_saber", () -> TestArena.arena(GrailGameTests::saber));
        TESTS.register("grail_partial_access", () -> TestArena.arena(GrailGameTests::partialAccess));
        TESTS.register("grail_archer", () -> TestArena.arena(GrailGameTests::archer));
        TESTS.register("grail_partial_access_ubw", () -> TestArena.arena(GrailGameTests::partialAccessUbw));
        TESTS.register("grail_lancer", () -> TestArena.arena(GrailGameTests::lancer));
        TESTS.register("grail_partial_access_gae_bolg", () -> TestArena.arena(GrailGameTests::partialAccessGaeBolg));
        TESTS.register("grail_rider", () -> TestArena.arena(GrailGameTests::rider));
        TESTS.register("grail_partial_access_bellerophon", () -> TestArena.arena(GrailGameTests::partialAccessBellerophon));
        TESTS.register("grail_caster", () -> TestArena.arena(GrailGameTests::caster));
        TESTS.register("grail_kojirou_summoning", () -> TestArena.arena(GrailGameTests::kojirouSummoning));
        TESTS.register("grail_partial_access_rule_breaker", () -> TestArena.arena(GrailGameTests::partialAccessRuleBreaker));
        TESTS.register("grail_assassin", () -> TestArena.arena(GrailGameTests::assassin));
        TESTS.register("grail_partial_access_tsubame_gaeshi", () -> TestArena.arena(GrailGameTests::partialAccessTsubameGaeshi));
        TESTS.register("grail_berserker", () -> TestArena.arena(GrailGameTests::berserker));
        TESTS.register("grail_partial_access_god_hand", () -> TestArena.arena(GrailGameTests::partialAccessGodHand));
        TESTS.register("grail_trance_mediumship", () -> TestArena.arena(GrailGameTests::tranceMediumship));
        TESTS.register("grail_npc_master", () -> TestArena.arena(GrailGameTests::npcMaster));
        TESTS.register("grail_war_event", () -> TestArena.arena(GrailGameTests::warEvent));
        TESTS.register("grail_taint", () -> TestArena.arena(GrailGameTests::taint));
        TESTS.register("grail_twisted_prize", () -> TestArena.arena(GrailGameTests::twistedPrize));
        TESTS.register("grail_avalon", () -> TestArena.arena(GrailGameTests::avalon));
        TESTS.register("grail_archer_rho_aias", () -> TestArena.arena(GrailGameTests::archerRhoAias));
        TESTS.register("grail_matou", () -> TestArena.arena(GrailGameTests::matou));
        TESTS.register("grail_caster_territory", () -> TestArena.arena(GrailGameTests::casterTerritory));
        TESTS.register("grail_chicken_blood_circle", () -> TestArena.arena(GrailGameTests::chickenBloodCircle));
        TESTS.register("grail_war_centre", () -> TestArena.arena(GrailGameTests::warCentre));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** Three seals from the Grail, one burnt as energy, the rest reclaimed when the Master falls, then the Overseer's. */
    private static void commandSpells(GameTestHelper h) {
        var overworld = h.getLevel().getServer().overworld();
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        ServerPlayer rin = MysticCodeGameTests.magus(h, 1.5, 1.5);
        h.assertFalse(CommandSpells.spend(rin, CommandSpells.Order.PRANA), "no seals, no order");

        CommandSpells.grant(rin);
        h.assertTrue(CommandSpells.strokes(rin) == CommandSpells.MAX, "the Grail grants three");
        MagusData d = ModAttachments.get(rin);
        d.setOd(0);
        d.setMana(0);
        h.assertTrue(CommandSpells.spend(rin, CommandSpells.Order.PRANA), "a seal burnt");
        h.assertTrue(CommandSpells.strokes(rin) == 2, "one stroke fades");
        h.assertTrue(d.od() == d.odMax() && d.mana() == d.manaCapacity(), "a vast store of magical energy");

        CommandSpells.lose(rin);
        h.assertTrue(CommandSpells.strokes(rin) == 0 && CommandSpells.pool(rin).reclaimed() == 2, "the Grail takes back what is left");
        CommandSpells.toOverseer(rin);
        h.assertTrue(CommandSpells.pool(rin).reclaimed() == 0 && CommandSpells.pool(rin).overseer() == 2, "and after the War the Overseer keeps them");
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        h.succeed();
    }

    /** A contract, spirit form and back, upkeep, Command Spell orders, Magic Resistance, and a Servant falling. */
    private static void servantContract(GameTestHelper h) {
        var level = h.getLevel();
        level.getServer().overworld().setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        ServerPlayer shirou = MysticCodeGameTests.magus(h, 1.5, 1.5);
        h.assertTrue(Servants.contract(shirou, ServantKind.ARTORIA), "the contract is made");
        h.assertFalse(Servants.contract(shirou, ServantKind.HERACLES), "one Servant to a Master");
        ServantEntity saber = Servants.body(shirou);
        h.assertTrue(saber != null && saber.kind() == ServantKind.ARTORIA, "Saber stands beside her Master");
        h.assertTrue(saber.getMaxHealth() == (float) ServantKind.ARTORIA.health(), "Endurance C: " + saber.getMaxHealth());

        saber.setHealth(50f);
        Servants.astralize(shirou);
        h.assertTrue(Servants.bond(shirou).spirit() && !saber.isAlive(), "spirit form: no body");
        ServantEntity again = Servants.materialize(shirou);
        h.assertTrue(again != null && again.getHealth() == 50f, "the same Servant takes a body again, wounds and all");

        MagusData d = ModAttachments.get(shirou);
        d.setMana(0);
        d.setOd(100);
        Servants.upkeep(shirou);
        float paid = 100 - d.od();
        h.assertTrue(Math.abs(paid - ServantKind.ARTORIA.upkeep()) < 1e-3, "upkeep from Od: " + paid);

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(8, 1, 8));
        float before = again.getHealth();
        again.damageCooldownTime = 0;
        again.hurtServer(level, level.damageSources().indirectMagic(golem, golem), 10f);
        h.assertTrue(before - again.getHealth() < 1.5f, "Magic Resistance A turns magecraft aside: " + (before - again.getHealth()));

        CommandSpells.grant(shirou);
        shirou.teleportTo(shirou.getX() + 10, shirou.getY(), shirou.getZ());
        h.assertTrue(CommandSpells.spend(shirou, CommandSpells.Order.COME) && again.distanceTo(shirou) < 2, "come to me");
        h.assertTrue(CommandSpells.spend(shirou, CommandSpells.Order.STAND_DOWN) && !again.canAttack(golem), "stand down");
        h.assertTrue(CommandSpells.strokes(shirou) == 1, "two seals spent");

        d.setMana(0);
        d.setOd(0);
        for (int i = 0; i < Servants.STARVE_SECONDS; i++) Servants.upkeep(shirou);
        h.assertFalse(Servants.bond(shirou).bound(), "with nothing to anchor it, the Servant fades");
        h.assertTrue(CommandSpells.strokes(shirou) == 0, "and the Master's last seal returns to the Grail");

        d.setOd(d.odMax());
        Servants.contract(shirou, ServantKind.HERACLES);
        ServantEntity berserker = Servants.body(shirou);
        h.assertTrue(ServantKind.HERACLES.upkeep() > 2 * ServantKind.ARTORIA.upkeep(), "a Berserker costs far more");
        berserker.kill(level);
        h.assertFalse(Servants.bond(shirou).bound(), "a fallen Servant ends the contract");
        level.getServer().overworld().setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        h.succeed();
    }

    /** The Summoning Ritual: a catalyst draws its hero, none draws the summoner's own affinity; Od and Command Spells. */
    private static void summoning(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);

        ServerPlayer shirou = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(shirou);
        float od = d.od();
        var avalon = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.AVALON.get());
        h.assertTrue(Summoning.summon(shirou, circle, avalon).equals(java.util.Optional.of(ServantKind.ARTORIA)), "Avalon draws King Arthur");
        h.assertTrue(Servants.body(shirou) != null && Servants.body(shirou).distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(circle)) < 1, "she stands on the circle");
        h.assertTrue(CommandSpells.strokes(shirou) == CommandSpells.MAX, "three Command Spells");
        h.assertTrue(Math.abs(od - d.od() - d.odMax() * Summoning.OD_SHARE / 100f) < 0.01f, "the rite costs Od");
        h.assertTrue(Summoning.summon(shirou, circle, avalon).isEmpty(), "one Servant to a Master");

        ServantKind[] got = new ServantKind[2];
        ServerPlayer rin = MysticCodeGameTests.magus(h, 6.5, 1.5);
        got[0] = Summoning.summon(rin, circle, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.SPENT_PENDANT.get())).orElse(null);
        h.assertTrue(got[0] == ServantKind.EMIYA, "the pendant Rin spent on him draws EMIYA");
        ServerPlayer illya = MysticCodeGameTests.magus(h, 8.5, 1.5);
        h.assertTrue(Summoning.summon(illya, circle, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.HERACLES_SLAB.get()))
                .equals(java.util.Optional.of(ServantKind.HERACLES)), "the axe-sword draws Heracles");

        ServerPlayer waver = MysticCodeGameTests.magus(h, 10.5, 1.5);
        got[1] = Summoning.summon(waver, circle, net.minecraft.world.item.ItemStack.EMPTY).orElse(null);
        h.assertTrue(got[1] == Summoning.affinity(waver) && got[1] != ServantKind.SASAKI_KOJIROU, "no catalyst: the summoner's own affinity");

        ServerPlayer tired = MysticCodeGameTests.magus(h, 12.5, 1.5);
        ModAttachments.get(tired).setOd(1);
        h.assertTrue(Summoning.summon(tired, circle, avalon).isEmpty(), "too little Od");
        h.succeed();
    }

    /** Excalibur at the Master's order and cost, recovery between releases, and Strike Air in a fight. */
    private static void saber(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer shirou = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(shirou, ServantKind.ARTORIA);
        ServantEntity saber = Servants.body(shirou);
        saber.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5)));
        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 14));
        saber.setTarget(golem);
        MagusData d = ModAttachments.get(shirou);
        d.setOd(d.odMax());
        float before = d.od() + d.mana();
        h.assertTrue(Servants.releaseNoblePhantasm(shirou), "Excalibur!");
        h.assertTrue(golem.getMaxHealth() - golem.getHealth() >= com.fatemagecraft.grail.NoblePhantasm.EXCALIBUR_DAMAGE - 0.01f, "the beam strikes: " + golem.getHealth());
        h.assertTrue(Math.abs(before - d.od() - d.mana() - com.fatemagecraft.grail.NoblePhantasm.EXCALIBUR.cost) < 0.01f, "the Master pays");
        h.assertFalse(Servants.releaseNoblePhantasm(shirou), "not again until she recovers");
        saber.npReady = 0;
        d.setOd(0);
        d.setMana(0);
        h.assertFalse(Servants.releaseNoblePhantasm(shirou), "a Master who cannot supply it");

        d.setOd(d.odMax());
        LivingEntity near = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 6));
        saber.setTarget(near);
        Servants.combatTick(saber);
        h.assertTrue(near.getHealth() < near.getMaxHealth(), "Strike Air: the wind round her blade let loose");
        h.succeed();
    }

    /** Partial Access: catalyst and offerings on pedestals, a borrowed Excalibur that fades; a wrong rite; a failed rite. */
    private static void partialAccess(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(2, 1, 4), new BlockPos(4, 1, 6)};
        net.minecraft.world.item.Item[] items = {com.fatemagecraft.registry.ModItems.AVALON.get(), net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.GLOWSTONE_DUST};
        int[] counts = {1, 4, 4};
        java.util.function.IntFunction<com.fatemagecraft.eye.RitualPedestalBlockEntity> ped = i ->
                (com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]));
        for (int i = 0; i < 3; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ped.apply(i).setItem(new net.minecraft.world.item.ItemStack(items[i], counts[i]));
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.EXCALIBUR)), "Partial Access: Excalibur");
        h.assertTrue(magus.getInventory().countItem(com.fatemagecraft.registry.ModItems.BORROWED_EXCALIBUR.get()) == 1, "borrowed");
        h.assertTrue(ped.apply(1).item().isEmpty() && ped.apply(0).item().is(items[0]), "offerings spent, the catalyst kept");

        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : magus.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BORROWED_EXCALIBUR.get())) stack = it;
        stack.set(com.fatemagecraft.registry.ModDataComponents.BORROWED_UNTIL.get(), 0L);
        stack.getItem().inventoryTick(stack, level, magus, null);
        h.assertTrue(stack.isEmpty(), "it fades back to its hero when its time is up");

        ped.apply(1).setItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 4));
        h.assertTrue(com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f).isEmpty(), "offerings that match no rite");

        ped.apply(1).setItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREEZE_ROD, 4));
        ped.apply(2).setItem(net.minecraft.world.item.ItemStack.EMPTY);
        MagusData d = ModAttachments.get(magus);
        d.setOd(d.odMax());
        d.setCircuitHeat(0);
        h.assertTrue(com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0.999f).isEmpty(), "the rite can fail");
        h.assertTrue(d.circuitHeat() > 0 && ped.apply(1).item().isEmpty(), "the formula turns on the magus, the offerings lost");
        h.succeed();
    }

    /** Unlimited Blade Works at the Master's order: swords loosed at every foe, the Master paying; Caladbolg II at range only. */
    private static void archer(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer rin = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(rin, ServantKind.EMIYA);
        ServantEntity archer = Servants.body(rin);
        archer.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5)));
        LivingEntity a = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 14));
        LivingEntity b = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(6, 1, 12));
        a.setNoGravity(true);   // the arena has no floor out there
        b.setNoGravity(true);
        archer.setTarget(a);
        MagusData d = ModAttachments.get(rin);
        d.setOd(d.odMax());
        float before = d.od() + d.mana();
        net.minecraft.world.phys.AABB box = archer.getBoundingBox().inflate(40);
        h.assertTrue(Servants.releaseNoblePhantasm(rin), "Unlimited Blade Works!");
        int blades = level.getEntitiesOfClass(com.fatemagecraft.projection.LaunchedBlade.class, box).size();
        h.assertTrue(blades == 2 * com.fatemagecraft.grail.NoblePhantasm.UBW_PER_FOE, "swords for each foe: " + blades);
        h.assertTrue(Math.abs(before - d.od() - d.mana() - com.fatemagecraft.grail.NoblePhantasm.UNLIMITED_BLADE_WORKS.cost) < 0.01f, "the Master pays");

        LivingEntity near = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(3, 1, 5));
        archer.setTarget(near);
        Servants.combatTick(archer);
        h.assertTrue(level.getEntitiesOfClass(com.fatemagecraft.projection.CaladbolgArrow.class, box).isEmpty(), "no Caladbolg II at arm's length");
        archer.setTarget(a);
        Servants.combatTick(archer);
        h.assertTrue(level.getEntitiesOfClass(com.fatemagecraft.projection.CaladbolgArrow.class, box).size() == 1, "Caladbolg II loosed at range");
        h.succeedWhen(() -> {
            h.assertTrue(a.getHealth() < a.getMaxHealth() && b.getHealth() < b.getMaxHealth(), "the swords strike both foes");
            h.assertTrue(rin.getHealth() == rin.getMaxHealth(), "and spare the Master");
        });
    }

    /** Partial Access to Unlimited Blade Works on Rin's pendant: a borrowed hill of swords, released once. */
    private static void partialAccessUbw(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(2, 1, 4), new BlockPos(4, 1, 6), new BlockPos(4, 1, 2),
                new BlockPos(6, 1, 6), new BlockPos(2, 1, 2)};
        net.minecraft.world.item.ItemStack[] laid = {new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.SPENT_PENDANT.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BLAZE_POWDER, 8)};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i])))
                    .setItem(i < 2 ? laid[i] : new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(magus);
        d.setOd(d.odMax());
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.UNLIMITED_BLADE_WORKS)), "Partial Access: Unlimited Blade Works");
        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : magus.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BORROWED_UNLIMITED_BLADE_WORKS.get())) stack = it;
        h.assertFalse(stack.isEmpty(), "borrowed");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 12));
        golem.setNoGravity(true);   // the arena has no floor out there
        magus.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy());
        stack.setCount(0);
        magus.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).use(level, magus, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(magus.getMainHandItem().isEmpty(), "released once, and spent");
        h.assertTrue(level.getEntitiesOfClass(com.fatemagecraft.projection.LaunchedBlade.class, magus.getBoundingBox().inflate(40)).size()
                == com.fatemagecraft.grail.NoblePhantasm.UBW_PER_FOE, "swords at the one foe");
        h.succeedWhen(() -> h.assertTrue(golem.getHealth() < golem.getMaxHealth(), "the swords strike"));
    }

    /** Gáe Bolg hurled at the Master's order strikes the foes round where it lands; thrust up close it takes the heart; arrows are turned aside. */
    private static void lancer(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer bazett = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(bazett, ServantKind.CU_CHULAINN);
        ServantEntity lancer = Servants.body(bazett);
        lancer.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5)));
        LivingEntity a = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 20));
        LivingEntity b = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(4, 1, 21));
        a.setNoGravity(true);   // the arena has no floor out there
        b.setNoGravity(true);
        lancer.setTarget(a);
        MagusData d = ModAttachments.get(bazett);
        d.setOd(d.odMax());
        float before = d.od() + d.mana();
        h.assertTrue(Servants.releaseNoblePhantasm(bazett), "Gáe Bolg, the Soaring Spear!");
        h.assertTrue(Math.abs(before - d.od() - d.mana() - com.fatemagecraft.grail.NoblePhantasm.GAE_BOLG_SOARING.cost) < 0.01f, "the Master pays");
        h.assertTrue(a.getHealth() < a.getMaxHealth() && b.getHealth() < b.getMaxHealth(), "the spearheads strike both foes");
        h.assertTrue(bazett.getHealth() == bazett.getMaxHealth(), "and spare the Master");

        LivingEntity near = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 6));
        lancer.setTarget(near);
        Servants.combatTick(lancer);
        h.assertTrue(near.isDeadOrDying(), "the thrust pierces the heart, whatever its health");

        var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, a, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        h.assertFalse(lancer.hurtServer(level, level.damageSources().arrow(arrow, a), 10f), "Protection from Arrows turns the arrow aside");
        h.assertTrue(lancer.getHealth() == lancer.getMaxHealth(), "unhurt by it");
        h.assertTrue(lancer.hurtServer(level, level.damageSources().mobAttack(a), 4f), "but not a blow struck in reach");
        h.succeed();
    }

    /** Partial Access to Gáe Bolg on the earring: a borrowed thrust that takes the heart, released once. */
    private static void partialAccessGaeBolg(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(4, 1, 6), new BlockPos(6, 1, 6)};
        net.minecraft.world.item.ItemStack[] laid = {new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.CU_EARRING.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE, 4),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PRISMARINE_SHARD, 4)};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]))).setItem(laid[i]);
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(magus);
        d.setOd(d.odMax());
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.GAE_BOLG)), "Partial Access: Gáe Bolg");
        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : magus.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BORROWED_GAE_BOLG.get())) stack = it;
        h.assertFalse(stack.isEmpty(), "borrowed");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 4));
        magus.snapTo(magus.getX(), magus.getY(), magus.getZ(), 0, 0);   // facing the golem
        magus.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy());
        stack.setCount(0);
        magus.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).use(level, magus, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(magus.getMainHandItem().isEmpty(), "released once, and spent");
        h.assertTrue(golem.isDeadOrDying(), "the heart pierced");
        h.succeed();
    }

    /** Bellerophon charges down its line; up close the blindfold comes off and Cybele stones; the chain draws a foe in; Blood Fort drains a crowd. */
    private static void rider(GameTestHelper h) {
        ServerPlayer sakura = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(sakura, ServantKind.MEDUSA);
        ServantEntity rider = Servants.body(sakura);
        var home = h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5));
        rider.snapTo(home);
        LivingEntity a = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 20));
        LivingEntity b = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(2, 1, 30));
        a.setNoGravity(true);   // the arena has no floor out there
        b.setNoGravity(true);
        rider.setTarget(a);
        MagusData d = ModAttachments.get(sakura);
        d.setOd(d.odMax());
        float before = d.od() + d.mana();
        h.assertTrue(Servants.releaseNoblePhantasm(sakura), "Bellerophon!");
        h.assertTrue(Math.abs(before - d.od() - d.mana() - com.fatemagecraft.grail.NoblePhantasm.BELLEROPHON.cost) < 0.01f, "the Master pays");
        h.assertTrue(a.getHealth() < a.getMaxHealth() && b.getHealth() < b.getMaxHealth(), "the comet strikes all down its line");
        h.assertTrue(rider.getZ() > home.z + 20, "and carries her with it");
        h.assertTrue(sakura.getHealth() == sakura.getMaxHealth(), "sparing the Master");

        rider.snapTo(home);
        rider.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        LivingEntity near = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 6));
        rider.setTarget(near);
        d.setOd(d.odMax());
        Servants.combatTick(rider);
        h.assertTrue(near.isDeadOrDying(), "the blindfold off, Cybele stones the golem through");

        rider.airReady = 0;
        LivingEntity far = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 13));
        far.setNoGravity(true);
        rider.setTarget(far);
        Servants.combatTick(rider);
        h.assertTrue(far.getHealth() < far.getMaxHealth() && far.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "the nail-dagger pierces and the chain binds");

        rider.airReady = 0;
        java.util.List<LivingEntity> crowd = java.util.List.of(h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(4, 1, 2)),
                h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(0, 1, 5)), h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(4, 1, 5)));
        rider.setTarget(crowd.get(0));
        d.setOd(d.odMax());
        Servants.combatTick(rider);
        h.assertTrue(crowd.stream().allMatch(LivingEntity::isDeadOrDying), "Blood Fort Andromeda dissolves them");
        h.assertTrue(sakura.getHealth() == sakura.getMaxHealth(), "but not her Master");
        h.succeed();
    }

    /** Partial Access to Bellerophon on the Etrurian mirror: a borrowed charge of light, released once. */
    private static void partialAccessBellerophon(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(4, 1, 6), new BlockPos(6, 1, 6), new BlockPos(6, 1, 2)};
        net.minecraft.world.item.ItemStack[] laid = {new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.ETRURIAN_MIRROR.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 4),
                new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BLOOD_VIAL.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER, 4)};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]))).setItem(laid[i]);
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(magus);
        d.setOd(d.odMax());
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.BELLEROPHON)), "Partial Access: Bellerophon");
        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : magus.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BORROWED_BELLEROPHON.get())) stack = it;
        h.assertFalse(stack.isEmpty(), "borrowed");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 9));
        golem.setNoGravity(true);
        magus.snapTo(magus.getX(), magus.getY(), magus.getZ(), 0, 0);   // facing the golem
        double z0 = magus.getZ();
        magus.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy());
        stack.setCount(0);
        magus.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).use(level, magus, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(magus.getMainHandItem().isEmpty(), "released once, and spent");
        h.assertTrue(golem.getHealth() < golem.getMaxHealth(), "the charge strikes");
        h.assertTrue(magus.getZ() > z0 + 10, "and carries the magus down its line");
        h.succeed();
    }

    /** Rain of Light at range; Rule Breaker severs Saber's contract and Caster takes her, Command Spells and all. */
    private static void caster(GameTestHelper h) {
        ServerPlayer kuzuki = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(kuzuki, ServantKind.MEDEA);
        ServantEntity caster = Servants.body(kuzuki);
        caster.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5)));
        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 14));
        golem.setNoGravity(true);   // the arena has no floor out there
        caster.setTarget(golem);
        MagusData d = ModAttachments.get(kuzuki);
        d.setOd(d.odMax());
        Servants.combatTick(caster);
        h.assertTrue(golem.getHealth() < golem.getMaxHealth() - Servants.RAIN_DAMAGE, "Rain of Light: beam after beam");

        ServerPlayer shirou = MysticCodeGameTests.magus(h, 6.5, 1.5);
        Servants.contract(shirou, ServantKind.ARTORIA);
        CommandSpells.grant(shirou);
        ServantEntity saber = Servants.body(shirou);
        saber.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 9.5)));
        saber.setNoGravity(true);
        saber.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 600, 1));
        caster.setTarget(saber);
        d.setOd(d.odMax());
        h.assertTrue(Servants.releaseNoblePhantasm(kuzuki), "Rule Breaker!");
        h.assertTrue(caster.distanceTo(saber) < 3, "she steps to Saber by spatial transfer");
        h.assertFalse(saber.hasEffect(net.minecraft.world.effect.MobEffects.SPEED), "the magecraft on her undone");
        h.assertFalse(Servants.bond(shirou).bound(), "Shirou's contract severed");
        h.assertTrue(saber.isAlive() && saber.held() && saber.master().equals(java.util.Optional.of(kuzuki.getUUID())), "Saber is Caster's now");
        h.assertTrue(CommandSpells.strokes(kuzuki) == CommandSpells.MAX && CommandSpells.strokes(shirou) == 0, "and the Command Spells with her");
        h.succeed();
    }

    /** Caster calls Sasaki Kojirou to the circle, his gate, and he cannot leave it. */
    private static void kojirouSummoning(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        ServerPlayer kuzuki = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(kuzuki, ServantKind.MEDEA);
        MagusData d = ModAttachments.get(kuzuki);
        Servants.astralize(kuzuki);
        d.setOd(d.odMax());
        h.assertTrue(Summoning.summon(kuzuki, circle, net.minecraft.world.item.ItemStack.EMPTY).isEmpty(), "Caster must stand there to call him");
        Servants.materialize(kuzuki);
        h.assertTrue(Summoning.summon(kuzuki, circle, net.minecraft.world.item.ItemStack.EMPTY).equals(java.util.Optional.of(ServantKind.SASAKI_KOJIROU)), "Assassin answers Caster");
        ServantEntity kojirou = h.getLevel().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == ServantKind.SASAKI_KOJIROU && k.master().equals(java.util.Optional.of(kuzuki.getUUID()))).getFirst();
        h.assertTrue(kojirou.held() && circle.equals(kojirou.gate()) && kojirou.master().equals(java.util.Optional.of(kuzuki.getUUID())), "bound to the gate, Caster his Master");
        h.assertTrue(Servants.bond(kuzuki).kind().equals(java.util.Optional.of(ServantKind.MEDEA)), "Kuzuki's contract is still with Caster");
        d.setOd(d.odMax());
        h.assertTrue(Summoning.summon(kuzuki, circle, net.minecraft.world.item.ItemStack.EMPTY).isEmpty(), "one gatekeeper only");
        kojirou.setNoGravity(true);
        kojirou.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1, 24.5)));
        h.succeedWhen(() -> h.assertTrue(kojirou.isAlive() && kojirou.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(circle))
                <= ServantEntity.GATE_RADIUS * ServantEntity.GATE_RADIUS, "back at the gate"));
    }

    /** Partial Access to Rule Breaker on the Colchian text: one stab severs a contract and undoes the magecraft on its target. */
    private static void partialAccessRuleBreaker(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(4, 1, 6), new BlockPos(6, 1, 6)};
        net.minecraft.world.item.ItemStack[] laid = {new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.COLCHIAN_TEXT.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD, 4),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER, 4)};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]))).setItem(laid[i]);
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(magus);
        d.setOd(d.odMax());
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.RULE_BREAKER)), "Partial Access: Rule Breaker");
        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : magus.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BORROWED_RULE_BREAKER.get())) stack = it;
        h.assertFalse(stack.isEmpty(), "borrowed");

        ServerPlayer other = MysticCodeGameTests.magus(h, 7.5, 1.5);
        Servants.contract(other, ServantKind.ARTORIA);
        ServantEntity saber = Servants.body(other);
        saber.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5)));
        saber.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 600, 1));
        magus.snapTo(magus.getX(), magus.getY(), magus.getZ(), 0, 0);   // facing her
        magus.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy());
        stack.setCount(0);
        magus.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).use(level, magus, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(magus.getMainHandItem().isEmpty(), "released once, and spent");
        h.assertFalse(saber.hasEffect(net.minecraft.world.effect.MobEffects.SPEED), "the magecraft on her undone");
        h.assertFalse(Servants.bond(other).bound(), "her contract severed");
        h.assertTrue(saber.master().isEmpty(), "and no one's now: only Caster's own takes a Servant");
        h.succeed();
    }

    /** Kojirou at his gate: Tsubame Gaeshi's cuts land at once, past a moment's invulnerability, for nothing; then the long blade. */
    private static void assassin(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        ServerPlayer kuzuki = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(kuzuki, ServantKind.MEDEA);
        MagusData d = ModAttachments.get(kuzuki);
        d.setOd(d.odMax());
        h.assertTrue(Summoning.summon(kuzuki, circle, net.minecraft.world.item.ItemStack.EMPTY).isPresent(), "Caster calls him to the gate");
        ServantEntity kojirou = h.getLevel().getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == ServantKind.SASAKI_KOJIROU && k.master().equals(java.util.Optional.of(kuzuki.getUUID()))).getFirst();
        h.assertTrue(com.fatemagecraft.grail.NoblePhantasm.primary(ServantKind.SASAKI_KOJIROU) == com.fatemagecraft.grail.NoblePhantasm.TSUBAME_GAESHI, "his technique is his Noble Phantasm");

        ServerPlayer rin = MysticCodeGameTests.magus(h, 8.5, 1.5);
        h.assertTrue(Summoning.summon(rin, circle, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.MOUNTAIN_GATE_STONE.get())).isEmpty(),
                "the gate's stone draws him to no magus's circle");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(4, 1, 7));
        golem.setNoGravity(true);
        kojirou.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1, 4.5)));
        kojirou.setTarget(golem);
        d.setOd(d.odMax());
        float paid = d.mana() + d.od();
        kojirou.airReady = 0; kojirou.npReady = 0;
        Servants.combatTick(kojirou);
        float lost = golem.getMaxHealth() - golem.getHealth();
        h.assertTrue(lost >= 2 * com.fatemagecraft.grail.NoblePhantasm.TSUBAME_GAESHI_CUT - 0.01f, "Tsubame Gaeshi: the cuts land as one (" + lost + ")");
        h.assertTrue(d.mana() + d.od() == paid, "pure technique: his Master pays nothing");
        h.assertTrue(kojirou.npReady > h.getLevel().getGameTime(), "and it comes again later");
        float struck = golem.getHealth();
        golem.damageCooldownTime = 20;   // just struck: a plain blow would be lost
        com.fatemagecraft.grail.NoblePhantasm.TSUBAME_GAESHI.release(kojirou, golem.getBoundingBox().getCenter().subtract(kojirou.getEyePosition()), x -> x == kuzuki);
        h.assertTrue(golem.getHealth() < struck, "the simultaneous cuts pass its moment of invulnerability");
        kojirou.setTarget(golem);
        float before = golem.getHealth();
        golem.damageCooldownTime = 0;
        kojirou.airReady = 0;
        Servants.combatTick(kojirou);
        h.assertTrue(golem.getHealth() < before, "between, the Monohoshi Zao reaches from where he stands");
        h.succeed();
    }

    /** Partial Access to Tsubame Gaeshi on the gate's stone: the borrowed Monohoshi Zao cuts again and again, not spent. */
    private static void partialAccessTsubameGaeshi(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(4, 1, 6), new BlockPos(6, 1, 6)};
        net.minecraft.world.item.ItemStack[] laid = {new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.MOUNTAIN_GATE_STONE.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER, 3)};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]))).setItem(laid[i]);
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(magus);
        d.setOd(d.odMax());
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.TSUBAME_GAESHI)), "Partial Access: Tsubame Gaeshi");
        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : magus.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BORROWED_MONOHOSHI_ZAO.get())) stack = it;
        h.assertFalse(stack.isEmpty(), "borrowed");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 4));
        golem.setNoGravity(true);
        golem.damageCooldownTime = 20;
        magus.snapTo(magus.getX(), magus.getY(), magus.getZ(), 0, 0);   // facing it
        magus.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy());
        stack.setCount(0);
        magus.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).use(level, magus, net.minecraft.world.InteractionHand.MAIN_HAND);
        float lost = golem.getMaxHealth() - golem.getHealth();
        h.assertTrue(lost >= 2 * com.fatemagecraft.grail.NoblePhantasm.TSUBAME_GAESHI_CUT - 0.01f, "the borrowed cuts land as one (" + lost + ")");
        h.assertFalse(magus.getMainHandItem().isEmpty(), "a technique: not spent by its release");
        h.assertTrue(magus.getCooldowns().isOnCooldown(magus.getMainHandItem()), "but it must be drawn again");
        h.succeed();
    }

    /** Heracles: God Hand's twelve lives, proof against what killed him, deaf to lesser blows; the axe-sword; Mad Enhancement. */
    private static void berserker(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer illya = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(illya);
        d.setOd(d.odMax());
        Servants.contract(illya, ServantKind.HERACLES);
        ServantEntity b = Servants.body(illya);
        h.assertTrue(b != null && b.lives == com.fatemagecraft.grail.NoblePhantasm.GOD_HAND_LIVES, "twelve lives");
        h.assertTrue(b.getBbHeight() > 2.4f, "a black giant, 253 cm (" + b.getBbHeight() + ")");
        h.assertTrue(com.fatemagecraft.grail.NoblePhantasm.primary(ServantKind.HERACLES) == null && !Servants.releaseNoblePhantasm(illya),
                "God Hand is always at work; Nine Lives is beyond a Berserker");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(4, 1, 6));
        golem.setNoGravity(true);
        LivingEntity zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 6));
        zombie.setNoGravity(true);
        float max = b.getMaxHealth();
        b.damageCooldownTime = 0;
        b.hurtServer(level, level.damageSources().mobAttack(golem), 20f);
        h.assertTrue(b.getHealth() == max, "a blow of B rank or lower does nothing");

        b.damageCooldownTime = 0;
        b.hurtServer(level, level.damageSources().mobAttack(golem), max * 1.3f);
        h.assertTrue(b.isAlive() && b.lives == 11 && b.getHealth() == max, "killed once, he rises again (" + b.lives + ")");
        b.damageCooldownTime = 0;
        b.hurtServer(level, level.damageSources().mobAttack(golem), max * 1.3f);
        h.assertTrue(b.lives == 11 && b.getHealth() == max, "what killed him once no longer works");
        b.damageCooldownTime = 0;
        b.hurtServer(level, level.damageSources().mobAttack(zombie), max * 3.3f);
        h.assertTrue(b.isAlive() && b.lives == 8, "a great blow takes several lives (" + b.lives + ")");

        b.setTarget(golem);
        Servants.toggleForm(illya);
        h.assertTrue(Servants.body(illya) == b, "Mad Enhancement: in a fight he will not go to spirit form");
        b.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1, 3.5)));
        b.airReady = 0;
        float before = golem.getHealth();
        Servants.combatTick(b);
        h.assertTrue(golem.getHealth() < before, "the axe-sword sweeps it");
        h.assertTrue(d.od() > 0 && b.airReady > level.getGameTime(), "and sweeps again later");

        CommandSpells.grant(illya);
        h.assertTrue(CommandSpells.spend(illya, CommandSpells.Order.STAND_DOWN) && b.getTarget() == null, "a Command Spell reaches him");
        Servants.toggleForm(illya);
        h.assertTrue(Servants.body(illya) == null, "calmed, he goes to spirit form");
        ServantEntity again = Servants.materialize(illya);
        h.assertTrue(again.lives == 8 && again.godHandProof.size() == 2, "spirit form keeps his lives and what he is proof against");

        again.lives = 1;
        again.damageCooldownTime = 0;
        again.hurtServer(level, level.damageSources().magic(), max * 2f);
        h.assertFalse(again.isAlive(), "the twelfth death is his last");
        h.assertFalse(Servants.bond(illya).bound(), "and the contract ends");
        h.succeed();
    }

    /** Partial Access to God Hand on the axe-sword: one of the twelve lives, borrowed, spent at a magus's death. */
    private static void partialAccessGodHand(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(4, 1, 6), new BlockPos(6, 1, 6)};
        net.minecraft.world.item.ItemStack[] laid = {new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.HERACLES_SLAB.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER, 4),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE)};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]))).setItem(laid[i]);
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(magus);
        d.setOd(d.odMax());
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.GOD_HAND)), "Partial Access: God Hand");
        h.assertTrue(magus.getInventory().contains(s -> s.is(com.fatemagecraft.registry.ModItems.BORROWED_GOD_HAND.get())), "borrowed");

        magus.hurtServer(level, level.damageSources().generic(), 1000f);
        h.assertTrue(magus.isAlive() && magus.getHealth() == magus.getMaxHealth(), "a death, and the magus rises again");
        h.assertFalse(magus.getInventory().contains(s -> s.is(com.fatemagecraft.registry.ModItems.BORROWED_GOD_HAND.get())), "one life: spent");
        h.succeed();
    }

    /** Trance Mediumship: refused a body too poor to hold a hero; Cú Chulainn within the magus, his parameters, Magic Resistance, Noble Phantasm and thrust; the strain when he leaves; a failed rite's backlash. */
    private static void tranceMediumship(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(4, 1, 4);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        BlockPos[] spots = {new BlockPos(6, 1, 4), new BlockPos(4, 1, 6), new BlockPos(6, 1, 6), new BlockPos(2, 1, 6)};
        java.util.function.Supplier<net.minecraft.world.item.ItemStack[]> laid = () -> new net.minecraft.world.item.ItemStack[]{
                new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.CU_EARRING.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE, 8),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PRISMARINE_SHARD, 8),
                new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BLOOD_VIAL.get(), com.fatemagecraft.grail.TranceMediumship.BLOOD)};
        java.util.function.IntFunction<com.fatemagecraft.eye.RitualPedestalBlockEntity> ped = i ->
                (com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]));
        Runnable lay = () -> { var items = laid.get(); for (int i = 0; i < spots.length; i++) ped.apply(i).setItem(items[i]); };
        for (BlockPos s : spots) h.setBlock(s, com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
        lay.run();
        ServerPlayer magus = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(magus);
        h.assertTrue(com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f).isEmpty(), "twenty circuits cannot hold a hero");
        h.assertTrue(!ped.apply(1).item().isEmpty() && d.od() == d.odMax(), "refused before anything is spent");

        d.setCircuitQuantity(60);
        d.setCircuitQuality(2.5f);
        d.setOd(d.odMax());
        d.setMana(d.manaCapacity());
        var got = com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f);
        h.assertTrue(got.isPresent() && com.fatemagecraft.grail.TranceMediumship.hero(magus) == ServantKind.CU_CHULAINN, "Cú Chulainn dwells in the magus");
        h.assertTrue(ped.apply(1).item().isEmpty() && ped.apply(0).item().is(com.fatemagecraft.registry.ModItems.CU_EARRING.get()), "offerings spent, the catalyst kept");
        h.assertTrue(magus.getMaxHealth() == 20 + 4 * ServantKind.CU_CHULAINN.endurance.value(), "Endurance C: " + magus.getMaxHealth());
        h.assertTrue(magus.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 5, "Strength B");

        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 4));
        magus.setHealth(magus.getMaxHealth());
        magus.damageCooldownTime = 0;
        magus.hurtServer(level, level.damageSources().indirectMagic(golem, golem), 10f);
        h.assertTrue(magus.getMaxHealth() - magus.getHealth() < 5f, "Magic Resistance C: " + (magus.getMaxHealth() - magus.getHealth()));

        float before = golem.getHealth();
        com.fatemagecraft.grail.TranceMediumship.strike(magus, golem);
        h.assertTrue(golem.getHealth() < before, "the thrust follows the magus's blow");

        float energy = d.od() + d.mana();
        h.assertTrue(Servants.releaseNoblePhantasm(magus) && d.od() + d.mana() < energy, "the Soaring Spear from the magus's own hand, the magus paying");
        h.assertFalse(Servants.releaseNoblePhantasm(magus), "once a trance");

        var s = com.fatemagecraft.grail.TranceMediumship.state(magus);
        magus.setData(ModAttachments.TRANCE, new com.fatemagecraft.grail.TranceMediumship.State(s.hero(), level.getGameTime(), s.npReady(), s.moveReady()));
        d.setCircuitHeat(0);
        com.fatemagecraft.grail.TranceMediumship.tick(magus);
        h.assertTrue(com.fatemagecraft.grail.TranceMediumship.hero(magus) == null && magus.getMaxHealth() == 20f, "he leaves, and his parameters with him");
        h.assertTrue(d.circuitHeat() >= com.fatemagecraft.grail.TranceMediumship.END_HEAT
                && magus.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "the body pays for having held him");

        lay.run();
        d.setOd(d.odMax());
        d.setMana(d.manaCapacity());
        d.setCircuitHeat(0);
        h.assertTrue(com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0.999f).isEmpty(), "the rite can fail");
        h.assertTrue(d.circuitHeat() >= com.fatemagecraft.grail.TranceMediumship.FAIL_HEAT && ped.apply(1).item().isEmpty()
                && com.fatemagecraft.grail.TranceMediumship.hero(magus) == null, "the trance tears through the circuits, the offerings lost");
        h.succeed();
    }

    /**
     * NPC Masters: each spawns with its Servant bound (a canon Master's own, a magus's by affinity, Caster's
     * Kojirou held at her Master's gate); the Servant defends its Master; the Master pays its upkeep from its own
     * store, orders its Noble Phantasm in a fight and calls its Servant with a Command Spell when hurt; its Servant
     * fallen, it has no seals and no Servant; slain, its seals go back to the Grail and its Servant is unanchored.
     */
    private static void npcMaster(GameTestHelper h) {
        var level = h.getLevel();
        java.util.function.IntSupplier reclaimed = () -> level.getServer().overworld().getData(ModAttachments.GRAIL_SPELLS).reclaimed();

        com.fatemagecraft.grail.NpcMaster bazett = com.fatemagecraft.grail.NpcMasters.spawn(level, h.absolutePos(new BlockPos(1, 1, 1)), com.fatemagecraft.grail.MasterProfile.BAZETT);
        ServantEntity lancer = bazett.servantEntity();
        h.assertTrue(lancer != null && lancer.kind() == ServantKind.CU_CHULAINN && lancer.masterEntity() == bazett && lancer.contracted(), "Bazett's Lancer, bound to her");
        h.assertTrue(bazett.seals == CommandSpells.MAX, "three seals");

        bazett.prana = 100;
        bazett.second(level);
        h.assertTrue(bazett.prana < 100 + com.fatemagecraft.grail.MasterProfile.BAZETT.regen - 0.01f, "she pays his upkeep: " + bazett.prana);

        lancer.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5)));
        LivingEntity a = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 20));
        a.setNoGravity(true);   // the arena has no floor out there
        lancer.setTarget(a);
        bazett.prana = 300;
        h.assertTrue(bazett.orderNoblePhantasm(lancer, a), "in a fight she orders Gáe Bolg");
        h.assertTrue(Math.abs(300 - bazett.prana - com.fatemagecraft.grail.NoblePhantasm.GAE_BOLG_SOARING.cost) < 0.01f, "paid from her store");
        h.assertTrue(a.getHealth() < a.getMaxHealth() && lancer.npReady > level.getGameTime(), "it strikes, and needs time again");
        h.assertFalse(bazett.orderNoblePhantasm(lancer, a), "not again at once");

        lancer.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 12.5)));
        lancer.setNoGravity(true);
        bazett.setHealth(bazett.getMaxHealth() / 3);
        bazett.setLastHurtByMob(a);
        bazett.second(level);
        h.assertTrue(bazett.seals == CommandSpells.MAX - 1 && lancer.distanceToSqr(bazett) < 4, "hurt, she calls him with a Command Spell");
        lancer.setNoGravity(false);

        int before = reclaimed.getAsInt();
        bazett.kill(level);
        h.assertTrue(reclaimed.getAsInt() == before + CommandSpells.MAX - 1, "slain, her seals go back to the Grail");
        h.assertFalse(lancer.contracted(), "and Lancer has no Master to anchor him");

        com.fatemagecraft.grail.NpcMaster magus = com.fatemagecraft.grail.NpcMasters.spawn(level, h.absolutePos(new BlockPos(6, 1, 1)), com.fatemagecraft.grail.MasterProfile.MAGUS);
        ServantEntity drawn = magus.servantEntity();
        h.assertTrue(drawn != null && drawn.kind() != ServantKind.SASAKI_KOJIROU, "a magus draws a Servant by affinity: " + (drawn == null ? null : drawn.kind()));
        before = reclaimed.getAsInt();
        drawn.lives = 0;
        drawn.kill(level);
        h.assertTrue(magus.servant() == null && magus.seals == 0 && reclaimed.getAsInt() == before + CommandSpells.MAX, "its Servant fallen, no Master any more");

        com.fatemagecraft.grail.NpcMaster kuzuki = com.fatemagecraft.grail.NpcMasters.spawn(level, h.absolutePos(new BlockPos(10, 1, 1)), com.fatemagecraft.grail.MasterProfile.KUZUKI);
        h.assertTrue(kuzuki.servantEntity().kind() == ServantKind.MEDEA && kuzuki.seals == 0, "Kuzuki: Caster, and no seals of his own");
        h.assertTrue(!level.getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), k -> k.kind() == ServantKind.SASAKI_KOJIROU && k.held()
                && k.masterEntity() == kuzuki && k.contracted()).isEmpty(), "and Kojirou, Caster's, at the gate");

        com.fatemagecraft.grail.NpcMaster rin = com.fatemagecraft.grail.NpcMasters.spawn(level, h.absolutePos(new BlockPos(4, 1, 6)), com.fatemagecraft.grail.MasterProfile.RIN);
        ServantEntity archer = rin.servantEntity();
        LivingEntity zombie = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(6, 1, 8));
        rin.hurtServer(level, level.damageSources().mobAttack(zombie), 2f);
        h.succeedWhen(() -> h.assertTrue(archer.getTarget() == zombie, "Archer turns on whoever strikes Rin"));
    }

    /** The War: seven seats and no class twice, a fallen Servant into the Lesser Grail, the last seat standing ends it. */
    private static void warEvent(GameTestHelper h) {
        var level = h.getLevel();
        var overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.GRAIL_WAR, com.fatemagecraft.grail.HolyGrailWar.State.NONE);
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        ServerPlayer chosen = MysticCodeGameTests.magus(h, 8.5, 8.5);
        BlockPos centre = h.absolutePos(new BlockPos(8, 1, 8));

        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.start(level, centre, 8), "the War begins");
        h.assertFalse(com.fatemagecraft.grail.HolyGrailWar.start(level, centre, 8), "not twice at once");
        var war = com.fatemagecraft.grail.HolyGrailWar.state(level);
        h.assertTrue(war.seats().size() == 7, "seven seats: " + war.seats());
        h.assertTrue(war.seats().stream().map(com.fatemagecraft.grail.HolyGrailWar.Seat::cls).distinct().count() == 7, "no class twice");
        var mine = war.seats().stream().filter(t -> t.player()).findFirst().orElse(null);
        h.assertTrue(mine != null && mine.pending() && mine.master().get().equals(chosen.getUUID())
                && mine.cls() == Summoning.affinity(chosen).servantClass, "the magus in the region is chosen, holding its affinity's class");
        h.assertTrue(CommandSpells.strokes(chosen) == CommandSpells.MAX, "and marked with Command Spells");

        java.util.Set<java.util.UUID> npcs = new java.util.HashSet<>();
        war.seats().stream().filter(t -> !t.player()).forEach(t -> t.master().ifPresent(npcs::add));
        var servants = level.getEntities(com.fatemagecraft.registry.ModEntities.SERVANT.get(), e -> e.isAlive() && e.master().map(npcs::contains).orElse(false));
        h.assertTrue(servants.stream().noneMatch(e -> e.kind() == ServantKind.SASAKI_KOJIROU && !e.held()), "Kojirou only through Caster");
        servants.forEach(e -> { e.setNoGravity(true); e.setNoAi(true); });

        int before = com.fatemagecraft.grail.HolyGrailWar.manifestations;
        ServantEntity first = servants.getFirst();
        first.lives = 0;
        first.kill(level);
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.state(level).fallen() == 1, "a fallen Servant goes into the Lesser Grail");
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.state(level).underway(), "the War goes on");

        for (ServantEntity e : servants.subList(1, servants.size())) { e.lives = 0; e.kill(level); }
        var after = com.fatemagecraft.grail.HolyGrailWar.state(level);
        h.assertTrue(after.phase() == com.fatemagecraft.grail.HolyGrailWar.Phase.ENDED && after.winner().map(chosen.getUUID()::equals).orElse(false),
                "the last seat standing: the Grail manifests for them " + after);
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.manifestations == before + 1, "the step 15 hook is reached once");
        GrailSpells pool = overworld.getData(ModAttachments.GRAIL_SPELLS);
        h.assertTrue(pool.reclaimed() == 0 && pool.overseer() > 0, "the Grail's seals pass to the Overseer: " + pool);

        overworld.setData(ModAttachments.GRAIL_WAR, com.fatemagecraft.grail.HolyGrailWar.State.NONE);
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        level.getEntities(com.fatemagecraft.registry.ModEntities.NPC_MASTER.get(), m -> npcs.contains(m.getUUID())).forEach(m -> m.discard());
        overworld.setData(ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);   // the winner's Third (step 15)
        h.succeed();
    }

    /** All the black mud within reach of {@code c}, and the farthest of it horizontally. */
    private static java.util.List<BlockPos> mud(net.minecraft.server.level.ServerLevel level, BlockPos c) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        int r = com.fatemagecraft.grail.BlackMudBlock.POUR_RADIUS + 6;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 4, r)))
            if (level.getBlockState(p).is(com.fatemagecraft.registry.ModBlocks.BLACK_MUD.get())) out.add(p.immutable());
        return out;
    }

    /**
     * The tainted Grail (step 14): with the rule off the Grail manifests clean; on, its black mud pours out round the
     * centre, curses and burns, runs no further than its bound and dries away; Saber in it turns Alter and releases
     * Excalibur Morgan; Angra Mainyu comes only by the Avesta into a tainted world and returns his wounds (Verg Avesta);
     * Partial Access reaches Excalibur Morgan.
     */
    private static void taint(GameTestHelper h) {
        var level = h.getLevel();
        var overworld = level.getServer().overworld();
        var rules = overworld.getGameRules();
        var rule = com.fatemagecraft.grail.HolyGrailWar.TAINTED.get();
        boolean was = rules.get(rule);
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        ServerPlayer winner = MysticCodeGameTests.magus(h, 1.5, 1.5);
        BlockPos centre = h.absolutePos(new BlockPos(8, 1, 8));
        var seat = new com.fatemagecraft.grail.HolyGrailWar.Seat(com.fatemagecraft.grail.ServantClass.SABER, java.util.Optional.of(winner.getUUID()), true, false, false);
        var underway = new com.fatemagecraft.grail.HolyGrailWar.State(com.fatemagecraft.grail.HolyGrailWar.Phase.UNDERWAY, java.util.List.of(seat), centre, 8, 6, 0, java.util.Optional.empty());

        int reach = com.fatemagecraft.grail.BlackMudBlock.POUR_RADIUS + 5;   // ground for the mud: the test world has none of its own
        for (int x = 8 - reach; x <= 8 + reach; x++)
            for (int z = 8 - reach; z <= 8 + reach; z++) h.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE);

        rules.set(rule, false, level.getServer());
        overworld.setData(ModAttachments.GRAIL_WAR, underway);
        com.fatemagecraft.grail.HolyGrailWar.end(level);
        h.assertTrue(mud(level, centre).isEmpty(), "a clean Grail pours no mud");

        rules.set(rule, true, level.getServer());
        overworld.setData(ModAttachments.GRAIL_WAR, underway);
        com.fatemagecraft.grail.HolyGrailWar.end(level);
        java.util.List<BlockPos> poured = mud(level, centre);
        h.assertTrue(poured.size() > 100, "the tainted Grail's contents pour out: " + poured.size());

        LivingEntity pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(8, 1, 10));
        com.fatemagecraft.grail.BlackMudBlock.swallow(level, pig);
        h.assertTrue(pig.hasEffect(com.fatemagecraft.registry.ModEffects.ALL_THE_WORLDS_EVILS) && pig.isOnFire() && pig.getHealth() < pig.getMaxHealth(),
                "the mud curses and burns the living");

        // it runs on a little and dries away, never past its bound
        int bound = com.fatemagecraft.grail.BlackMudBlock.POUR_RADIUS + com.fatemagecraft.grail.BlackMudBlock.POUR_SPREAD + 1;
        for (int round = 0; round < 3 * com.fatemagecraft.grail.BlackMudBlock.AGES; round++)
            for (BlockPos p : mud(level, centre)) {
                h.assertTrue(Math.max(Math.abs(p.getX() - centre.getX()), Math.abs(p.getZ() - centre.getZ())) <= bound, "the mud stays in its bound: " + p);
                var st = level.getBlockState(p);
                if (st.is(com.fatemagecraft.registry.ModBlocks.BLACK_MUD.get())) st.tick(level, p, level.getRandom());
            }
        h.assertTrue(mud(level, centre).isEmpty(), "and it dies down");

        // Saber swallowed by the mud: Saber Alter, and Excalibur Morgan
        ServerPlayer sakura = MysticCodeGameTests.magus(h, 3.5, 1.5);
        Servants.contract(sakura, ServantKind.ARTORIA);
        ServantEntity saber = Servants.body(sakura);
        saber.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 1, 3.5)));
        com.fatemagecraft.grail.BlackMudBlock.swallow(level, saber);
        h.assertTrue(saber.kind() == ServantKind.ARTORIA_ALTER && Servants.bond(sakura).kind().orElse(null) == ServantKind.ARTORIA_ALTER,
                "Saber is blackened: Saber Alter, her contract the same");
        h.assertTrue(saber.kind().magicResistance() < ServantKind.ARTORIA.magicResistance() && saber.kind().skill("riding") == null,
                "her Magic Resistance a rank lower, her Riding lost");
        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(3, 1, 16));
        golem.setNoGravity(true);
        saber.setTarget(golem);
        MagusData d = ModAttachments.get(sakura);
        d.setOd(d.odMax());
        h.assertTrue(Servants.releaseNoblePhantasm(sakura), "Excalibur Morgan!");
        h.assertTrue(golem.getMaxHealth() - golem.getHealth() >= com.fatemagecraft.grail.NoblePhantasm.EXCALIBUR_DAMAGE - 0.01f, "the black beam strikes: " + golem.getHealth());
        saber.discard();

        // Angra Mainyu: the Avesta draws him only into a tainted world
        BlockPos at = new BlockPos(12, 1, 3);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos circle = h.absolutePos(at);
        ServerPlayer bazett = MysticCodeGameTests.magus(h, 12.5, 1.5);
        ModAttachments.get(bazett).setOd(ModAttachments.get(bazett).odMax());
        var avesta = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.AVESTA.get());
        rules.set(rule, false, level.getServer());
        h.assertTrue(Summoning.summon(bazett, circle, avesta).isEmpty(), "a clean Grail: the Avesta stays silent");
        rules.set(rule, true, level.getServer());
        h.assertTrue(Summoning.summon(bazett, circle, avesta).equals(java.util.Optional.of(ServantKind.ANGRA_MAINYU)), "a tainted one: Avenger");
        ServantEntity avenger = Servants.body(bazett);
        h.assertTrue(avenger != null && avenger.kind().servantClass == com.fatemagecraft.grail.ServantClass.AVENGER, "the Extra class");

        // Verg Avesta: the wound he lives through goes back to who dealt it
        LivingEntity brute = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(12, 1, 6));
        brute.setNoGravity(true);
        float before = avenger.getHealth();
        avenger.hurtServer(level, level.damageSources().mobAttack((net.minecraft.world.entity.Mob) brute), 10f);
        float taken = before - avenger.getHealth();
        h.assertTrue(taken > 0 && Math.abs(brute.getMaxHealth() - brute.getHealth() - taken) < 0.01f,
                "Verg Avesta returns the wound: " + taken + " vs " + (brute.getMaxHealth() - brute.getHealth()));
        float bruteBefore = brute.getHealth();
        avenger.setTarget(brute);
        avenger.npReady = 0;
        h.assertTrue(Servants.releaseNoblePhantasm(bazett), "Verg Avesta released");
        h.assertTrue(bruteBefore - brute.getHealth() >= avenger.getMaxHealth() - avenger.getHealth() - 0.01f, "the wounds he bears, sent back at once");
        avenger.discard();

        // Partial Access: Avalon with the blackened offerings borrows Excalibur Morgan
        BlockPos[] spots = {new BlockPos(14, 1, 3), new BlockPos(10, 1, 3), new BlockPos(12, 1, 5), new BlockPos(12, 1, 1)};
        net.minecraft.world.item.Item[] items = {com.fatemagecraft.registry.ModItems.AVALON.get(), net.minecraft.world.item.Items.DIAMOND,
                net.minecraft.world.item.Items.WITHER_ROSE, net.minecraft.world.item.Items.COAL};
        int[] counts = {1, 4, 1, 4};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i])))
                    .setItem(new net.minecraft.world.item.ItemStack(items[i], counts[i]));
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 12.5, 4.5);
        ModAttachments.get(magus).setOd(ModAttachments.get(magus).odMax());
        h.assertTrue(com.fatemagecraft.grail.SpiritualEvocation.perform(magus, circle, 0f).equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.EXCALIBUR_MORGAN)),
                "Partial Access: Excalibur Morgan");
        h.assertTrue(magus.getInventory().countItem(com.fatemagecraft.registry.ModItems.BORROWED_EXCALIBUR_MORGAN.get()) == 1, "borrowed");

        rules.set(rule, was, level.getServer());
        for (int x = 8 - reach; x <= 8 + reach; x++)
            for (int z = 8 - reach; z <= 8 + reach; z++) h.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.AIR);
        overworld.setData(ModAttachments.GRAIL_WAR, com.fatemagecraft.grail.HolyGrailWar.State.NONE);
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        overworld.setData(ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);   // the winner's Third (step 15)
        h.succeed();
    }

    /**
     * The twisted prize (step 15): a tainted Grail pours its mud and grants its winner the Third through All the
     * World's Evils: cursed at once, the Dress of Heaven burning, the body coming back cursed, a soul put in a vessel
     * swallowed by the mud.
     */
    private static void twistedPrize(GameTestHelper h) {
        var level = h.getLevel();
        var overworld = level.getServer().overworld();
        boolean was = overworld.getGameRules().get(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get());
        overworld.setData(ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
        int reach = com.fatemagecraft.grail.BlackMudBlock.POUR_RADIUS + 5;   // ground for the mud
        for (int x = 8 - reach; x <= 8 + reach; x++)
            for (int z = 8 - reach; z <= 8 + reach; z++) h.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE);
        ServerPlayer kirei = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer gil = MysticCodeGameTests.magus(h, 3.5, 1.5);
        var evils = com.fatemagecraft.registry.ModEffects.ALL_THE_WORLDS_EVILS;

        MagicGameTests.winWar(h, kirei, true);
        h.assertTrue(!mud(level, h.absolutePos(new BlockPos(8, 1, 8))).isEmpty(), "the black mud still pours");
        h.assertTrue(com.fatemagecraft.magic.MagicService.magicOf(kirei).equals(java.util.Optional.of(com.fatemagecraft.magic.TrueMagic.THIRD))
                && com.fatemagecraft.magic.third.HeavensFeel.twisted(kirei), "the wish granted in the worst way: the Third, twisted");
        h.assertTrue(kirei.hasEffect(evils), "through All the World's Evils");

        // the endless energy burns
        com.fatemagecraft.magic.third.HeavensFeel.dress(kirei);
        kirei.removeAllEffects();
        kirei.clearFire();
        kirei.setHealth(kirei.getMaxHealth());
        MagusData d = ModAttachments.get(kirei);
        d.setOd(0);
        com.fatemagecraft.magic.third.HeavensFeel.pulse(kirei);
        h.assertTrue(d.od() == d.odMax(), "the black Dress: full");
        h.assertTrue(kirei.hasEffect(evils), "and cursed");
        h.assertTrue(kirei.isOnFire(), "but burning");   // its damage too, in survival (a mock player counts as creative)
        com.fatemagecraft.magic.third.HeavensFeel.dress(kirei);

        // the body comes back cursed
        kirei.removeAllEffects();
        kirei.setHealth(1f);
        h.assertTrue(MagicGameTests.dies(kirei) && kirei.getHealth() > 1f && kirei.hasEffect(evils), "he comes back, steeped in the curse");

        // a soul into a vessel: the vessel corrupted
        com.fatemagecraft.magic.third.HeavensFeel.departed(gil, gil);
        BlockPos body = new BlockPos(1, 1, 5);
        h.setBlock(body, com.fatemagecraft.registry.ModBlocks.PUPPET_BODY.get());
        h.assertTrue(com.fatemagecraft.magic.third.HeavensFeel.materialize(kirei) && gil.hasEffect(evils), "the soul wakes in the mud");

        h.setBlock(body, net.minecraft.world.level.block.Blocks.AIR);
        for (BlockPos p : mud(level, h.absolutePos(new BlockPos(8, 1, 8)))) level.setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        for (int x = 8 - reach; x <= 8 + reach; x++)
            for (int z = 8 - reach; z <= 8 + reach; z++) h.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.AIR);
        overworld.getGameRules().set(com.fatemagecraft.grail.HolyGrailWar.TAINTED.get(), was, level.getServer());
        overworld.setData(ModAttachments.GRAIL_WAR, com.fatemagecraft.grail.HolyGrailWar.State.NONE);
        overworld.setData(ModAttachments.GRAIL_SPELLS, GrailSpells.NONE);
        overworld.setData(ModAttachments.MAGICIANS, com.fatemagecraft.magic.Magicians.NONE);
        h.succeed();
    }

    /** Avalon with its owner: fast free healing near Artoria, her release of it as a barrier, and its Partial Access rite. */
    private static void avalon(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer shirou = MysticCodeGameTests.magus(h, 1.5, 1.5);
        Servants.contract(shirou, ServantKind.ARTORIA);
        ServantEntity saber = Servants.body(shirou);
        h.assertFalse(Servants.releaseSecond(shirou), "she holds Avalon only when its holder gives it back");
        com.fatemagecraft.emiya.Avalon.seal(shirou);
        h.assertTrue(com.fatemagecraft.emiya.Avalon.kingNear(shirou), "its owner is his Servant, and near");
        MagusData d = ModAttachments.get(shirou);
        d.setOd(d.odMax());
        float od = d.od();
        shirou.setHealth(4f);
        shirou.tickCount = 20;
        com.fatemagecraft.emiya.Avalon.Events.onTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(shirou));
        h.assertTrue(shirou.getHealth() >= 4f + com.fatemagecraft.emiya.Avalon.KING_HEAL - 0.01f && d.od() == od, "healed fast, on the king's energy, not his Od");

        float before = d.od() + d.mana();
        h.assertTrue(Servants.releaseSecond(shirou), "Avalon: the Everdistant Utopia");
        h.assertTrue(Math.abs(before - d.od() - d.mana() - com.fatemagecraft.grail.NoblePhantasm.AVALON.cost) < 0.01f, "the Master pays");
        h.assertTrue(com.fatemagecraft.emiya.Avalon.barrier(saber) && com.fatemagecraft.emiya.Avalon.shields(saber), "the barrier stands round her, the Magics turned away");
        LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(1, 1, 4));
        float hp = saber.getHealth();
        saber.hurtServer(level, level.damageSources().mobAttack(golem), 30f);
        h.assertTrue(saber.getHealth() == hp, "no harm reaches her");

        // a magus borrows it by Partial Access, Avalon itself the catalyst
        BlockPos at = new BlockPos(6, 1, 8);
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get());
        BlockPos[] spots = {new BlockPos(8, 1, 8), new BlockPos(4, 1, 8), new BlockPos(6, 1, 10), new BlockPos(6, 1, 6)};
        net.minecraft.world.item.ItemStack[] laid = {new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.AVALON.get()),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 4), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LAPIS_LAZULI, 4),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLOW_BERRIES, 2)};
        for (int i = 0; i < spots.length; i++) {
            h.setBlock(spots[i], com.fatemagecraft.registry.ModBlocks.RITUAL_PEDESTAL.get());
            ((com.fatemagecraft.eye.RitualPedestalBlockEntity) level.getBlockEntity(h.absolutePos(spots[i]))).setItem(laid[i]);
        }
        ServerPlayer magus = MysticCodeGameTests.magus(h, 6.5, 12.5);
        var md = ModAttachments.get(magus);
        md.setOd(md.odMax());
        h.assertTrue(com.fatemagecraft.grail.SpiritualEvocation.perform(magus, h.absolutePos(at), 0f).equals(java.util.Optional.of(com.fatemagecraft.grail.NoblePhantasm.AVALON)), "Partial Access: Avalon");
        net.minecraft.world.item.ItemStack borrowed = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : magus.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BORROWED_AVALON.get())) borrowed = it;
        magus.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, borrowed.copy());
        borrowed.setCount(0);
        magus.getMainHandItem().use(level, magus, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(com.fatemagecraft.emiya.Avalon.barrier(magus) && magus.getMainHandItem().isEmpty(), "released round the magus once, and spent");
        h.succeed();
    }

    /** EMIYA raises Rho Aias before his Master against a volley, the Master paying; a petal holds; not again at once. */
    private static void archerRhoAias(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer rin = MysticCodeGameTests.magus(h, 4.5, 4.5);
        rin.setNoGravity(true);
        Servants.contract(rin, ServantKind.EMIYA);
        ServantEntity archer = Servants.body(rin);
        archer.setNoGravity(true);
        h.assertFalse(Servants.guard(archer), "nothing flies at her");
        var c = rin.getBoundingBox().getCenter();
        java.util.List<net.minecraft.world.entity.projectile.arrow.Arrow> arrows = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            var a = new net.minecraft.world.entity.projectile.arrow.Arrow(level, c.x - 1 + i, c.y, c.z + 10, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
            a.setNoGravity(true);
            a.setPos(c.x - 1 + i, c.y, c.z + 10);
            a.setDeltaMovement(c.subtract(a.position()).normalize().scale(1.5));
            level.addFreshEntity(a);
            arrows.add(a);
        }
        MagusData d = ModAttachments.get(rin);
        float before = d.od() + d.mana();
        h.assertTrue(Servants.guard(archer), "Rho Aias!");
        var shield = com.fatemagecraft.projection.RhoAiasEntity.heldBy(archer);
        h.assertTrue(shield != null && shield.petals() == Servants.RHO_AIAS_PETALS, "all seven petals");
        h.assertTrue(shield.position().z > c.z && shield.facing().z > 0.9, "between her and the volley, facing it");
        h.assertTrue(Math.abs(before - d.od() - d.mana() - Servants.RHO_AIAS_COST) < 0.01f, "the Master pays");
        var a = arrows.get(1);
        a.setPos(shield.position().add(0, 0, 0.3));
        a.setDeltaMovement(0, 0, -1);
        shield.tick();
        h.assertTrue(a.isRemoved(), "the petals stop it");
        h.assertFalse(Servants.guard(archer), "not again at once");
        h.succeed();
    }

    /** The Book of False Attendant made by a Command Spell and obeyed; Crest Worms binding a Servant; a Command Spell cutting them off. */
    private static void matou(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer sakura = MysticCodeGameTests.magus(h, 1.5, 1.5);
        ServerPlayer shinji = MysticCodeGameTests.magus(h, 8.5, 1.5);
        Servants.contract(sakura, ServantKind.MEDUSA);
        ServantEntity rider = Servants.body(sakura);
        CommandSpells.grant(sakura);
        h.assertFalse(CommandSpells.spend(sakura, CommandSpells.Order.FALSE_ATTENDANT) || CommandSpells.strokes(sakura) != 3, "no book, no worm: no seal spent");
        sakura.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOOK));
        sakura.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.CREST_WORM.get()));
        h.assertTrue(CommandSpells.spend(sakura, CommandSpells.Order.FALSE_ATTENDANT) && CommandSpells.strokes(sakura) == 2, "a Command Spell makes the book");
        net.minecraft.world.item.ItemStack book = net.minecraft.world.item.ItemStack.EMPTY;
        for (var it : sakura.getInventory()) if (it.is(com.fatemagecraft.registry.ModItems.BOOK_OF_FALSE_ATTENDANT.get())) book = it;
        h.assertTrue(!book.isEmpty(), "the Book of False Attendant");
        shinji.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, book.copy());
        book.setCount(0);
        book = shinji.getMainHandItem();
        shinji.tickCount = 20;
        book.getItem().inventoryTick(book, level, shinji, null);
        h.assertTrue(rider.leader() == shinji, "Rider follows the one who carries it");
        MagusData sd = ModAttachments.get(sakura);
        sd.setOd(sd.odMax());
        float before = sd.od() + sd.mana();
        h.assertTrue(Servants.releaseNoblePhantasm(sakura, shinji), "Bellerophon at Shinji's order");
        h.assertTrue(sd.od() + sd.mana() < before, "Sakura still supplies her");
        rider.teleportTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 9.5)).x, rider.getY(), h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 9.5)).z);
        shinji.setShiftKeyDown(true);
        book.use(level, shinji, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(rider.distanceTo(shinji) < 1.5 && com.fatemagecraft.grail.FalseAttendantBook.strokes(book) == 0, "its one order: come");
        h.assertTrue(book.use(level, shinji, net.minecraft.world.InteractionHand.MAIN_HAND) == net.minecraft.world.InteractionResult.FAIL, "and no more");

        // Crest Worms in a Servant: Zouken's worm binds Illya's Kojirou once he is brought low; her Command Spell cuts it off
        ServerPlayer zouken = MysticCodeGameTests.magus(h, 12.5, 12.5);
        com.fatemagecraft.matou.Matou.implant(zouken, 8, 2);
        ServerPlayer illya = MysticCodeGameTests.magus(h, 14.5, 12.5);
        Servants.contract(illya, ServantKind.SASAKI_KOJIROU);
        ServantEntity kojirou = Servants.body(illya);
        h.assertFalse(com.fatemagecraft.matou.Puppets.bind(zouken, kojirou), "a Servant whole throws the worm off");
        kojirou.setHealth(kojirou.getMaxHealth() / 3);
        h.assertTrue(com.fatemagecraft.matou.Puppets.bind(zouken, kojirou) && kojirou.leader() == zouken, "brought low, the worm holds him");
        h.assertTrue(kojirou.contracted(), "his contract is still Illya's");
        CommandSpells.grant(illya);
        h.assertTrue(CommandSpells.spend(illya, CommandSpells.Order.CUT_WORMS) && !com.fatemagecraft.matou.Puppets.of(kojirou).bound()
                && kojirou.leader() == illya, "a Command Spell cuts the worms off");

        // the contract it named gone, the book burns
        sakura.setData(ModAttachments.SERVANT, com.fatemagecraft.grail.ServantBond.NONE);
        book.getItem().inventoryTick(book, level, shinji, null);
        h.assertTrue(book.isEmpty(), "the book burns");
        rider.discard();
        kojirou.discard();
        h.succeed();
    }

    /** Territory Creation draws on the people in her Master's Workshop; Atlas presses a foe down; Trofa carries her away. */
    private static void casterTerritory(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer kuzuki = MysticCodeGameTests.magus(h, 3.5, 3.5);
        Servants.contract(kuzuki, ServantKind.MEDEA);
        ServantEntity caster = Servants.body(kuzuki);
        caster.setNoGravity(true);
        LivingEntity villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(6, 1, 6));
        villager.setNoGravity(true);
        h.assertTrue(Servants.territory(caster) == 0, "no Workshop of her Master's: no Temple");
        BlockPos rel = new BlockPos(4, 1, 4);
        h.setBlock(rel, com.fatemagecraft.registry.ModBlocks.WORKSHOP_CORE.get());
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(kuzuki, (com.fatemagecraft.field.WorkshopBlockEntity) level.getBlockEntity(h.absolutePos(rel)));
            MagusData d = ModAttachments.get(kuzuki);
            d.setMana(0);
            h.assertTrue(Servants.territory(caster) >= 1, "her Temple draws on the people in it");
            h.assertTrue(villager.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) && d.mana() > 0, "their life force hers, her Master's Mana filled");

            LivingEntity golem = h.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(3, 1, 9));
            golem.setNoGravity(true);
            caster.setTarget(golem);
            d.setOd(d.odMax());
            Servants.combatTick(caster);
            h.assertTrue(golem.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) && golem.getHealth() < golem.getMaxHealth(), "Atlas presses it down");

            golem.teleportTo(caster.getX() + 1, caster.getY(), caster.getZ());
            caster.airReady = 0;
            var was = caster.position();
            Servants.combatTick(caster);
            h.assertTrue(caster.position().distanceTo(was) > Servants.TROFA_DISTANCE - 1, "Trofa: she is elsewhere at once");
            caster.discard();
            golem.discard();
            villager.discard();
        }).thenSucceed();
    }

    /** Waver's circle: the blood of three fresh chickens and bone meal draw a Summoning Circle, no mercury needed. */
    private static void chickenBloodCircle(GameTestHelper h) {
        var level = h.getLevel();
        var key = net.minecraft.resources.ResourceKey.create(Registries.RECIPE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "summoning_circle_chicken_blood"));
        var recipe = level.getServer().getRecipeManager().byKey(key);
        h.assertTrue(recipe.isPresent(), "the chicken-blood circle is a recipe");
        var chicken = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHICKEN);
        var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 2, java.util.List.of(chicken, chicken.copy(), chicken.copy(),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE_MEAL)));
        h.assertTrue(recipe.get().value() instanceof net.minecraft.world.item.crafting.CraftingRecipe r && r.matches(input, level)
                && r.assemble(input).is(com.fatemagecraft.registry.ModBlocks.SUMMONING_CIRCLE.get().asItem()), "three fresh chickens and bone meal draw the circle");
        h.succeed();
    }

    /**
     * The War centres on a Ryuudou Temple in reach before a Church, on the Church when there is no temple, else where
     * it was called; and the real search finds neither in the test world (it generates no structures), so falls back.
     */
    private static void warCentre(GameTestHelper h) {
        BlockPos called = new BlockPos(0, 64, 0), temple = new BlockPos(300, 70, -40), church = new BlockPos(-120, 66, 90);
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.centreFor(called, k -> k == com.fatemagecraft.grail.HolyGrailWar.RYUUDOU ? temple
                : k == com.fatemagecraft.grail.HolyGrailWar.CHURCH ? church : null).equals(temple), "the temple over the Greater Grail, before the Church");
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.centreFor(called, k -> k == com.fatemagecraft.grail.HolyGrailWar.CHURCH ? church : null).equals(church),
                "no temple: the Overseer's Church");
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.centreFor(called, k -> null).equals(called), "neither: where it was called");
        BlockPos here = h.absolutePos(BlockPos.ZERO);
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.centreFor(h.getLevel(), here).equals(here), "the real search, nothing generated: where it was called");
        // step 17: where the War puts the canon Masters who have a home
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.homeOf(com.fatemagecraft.grail.MasterProfile.ILLYA) == com.fatemagecraft.grail.HolyGrailWar.EINZBERN
                && com.fatemagecraft.grail.HolyGrailWar.homeOf(com.fatemagecraft.grail.MasterProfile.KUZUKI) == com.fatemagecraft.grail.HolyGrailWar.RYUUDOU
                && com.fatemagecraft.grail.HolyGrailWar.homeOf(com.fatemagecraft.grail.MasterProfile.RIN) == null, "Illya lives in Einzbern Castle, Kuzuki at Ryuudou Temple, Rin nowhere of these");
        h.assertTrue(com.fatemagecraft.grail.HolyGrailWar.home(h.getLevel(), com.fatemagecraft.grail.MasterProfile.ILLYA, here) == null, "no castle generated: Illya is placed round the region like the rest");
        h.succeed();
    }
}
