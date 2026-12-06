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
}
