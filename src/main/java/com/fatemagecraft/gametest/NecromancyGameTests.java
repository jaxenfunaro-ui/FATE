package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.necromancy.DeathGround;
import com.fatemagecraft.necromancy.RaisedDead;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for Necromancy, each bound to a test_instance JSON. */
public final class NecromancyGameTests {
    private NecromancyGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("necromancy_death_ground", () -> TestArena.arena(NecromancyGameTests::deathGround));
        TESTS.register("necromancy_raise_corpse", () -> TestArena.arena(NecromancyGameTests::raiseCorpse));
        TESTS.register("necromancy_cobbled_monster", () -> TestArena.arena(NecromancyGameTests::cobbledMonster));
        TESTS.register("necromancy_psychoscopy", () -> TestArena.arena(NecromancyGameTests::psychoscopy));
        TESTS.register("necromancy_plunder_crest", () -> TestArena.arena(NecromancyGameTests::plunderCrest));
        TESTS.register("necromancy_raven_and_heads", () -> TestArena.arena(NecromancyGameTests::ravenAndHeads));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static void deathGround(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos here = h.absolutePos(new BlockPos(2, 1, 2));
        float before = DeathGround.drench(level, here);

        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2));
        zombie.kill(level);
        h.assertTrue(Math.abs(DeathGround.drench(level, here) - before - 1f) < 1e-3, "a quiet death soaks in a little");

        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(2, 1, 2));   // same block: a neighbour may lie over a chunk border
        var skeleton = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(3, 1, 3));
        villager.hurtServer(level, level.damageSources().mobAttack(skeleton), 1000f);
        h.assertTrue(Math.abs(DeathGround.drench(level, here) - before - 1f - DeathGround.HUMAN * DeathGround.VIOLENT) < 1e-3,
                "a human being's violent death drenches it");

        float d = DeathGround.drench(level, here);
        h.assertTrue(Math.abs(DeathGround.mysteryFactor(level, here) - (1f + Math.min(1f, d / DeathGround.FULL))) < 1e-4,
                "necromancy grows stronger on drenched ground");
        h.assertTrue(DeathGround.drench(level, here.offset(64, 0, 64)) == 0f, "ground elsewhere is untouched");
        h.assertTrue(Math.abs(new DeathGround.Soak(10f, 0).at(DeathGround.HALF_LIFE) - 5f) < 1e-4, "and the residual thoughts fade");
        h.succeed();
    }

    private static void raiseCorpse(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var d = com.fatemagecraft.registry.ModAttachments.get(p);
        var level = h.getLevel();
        var craft = com.fatemagecraft.registry.ModMagecraft.RAISE_CORPSE.get();
        var skeleton = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(8, 1, 8));
        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 1, 6));

        craft.perform(p, level, d, 2f);
        h.assertTrue(RaisedDead.raisedBy(p).isEmpty(), "no body, nothing rises");
        h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(4, 1, 2)).kill(level);
        craft.perform(p, level, d, 2f);
        var raised = RaisedDead.raisedBy(p);
        h.assertTrue(raised.size() == 1, "the fresh body rises and serves its master");
        var z = raised.get(0);
        h.assertTrue(z.isPersistenceRequired(), "the raised dead stay for good");
        h.assertTrue(z.getMaxHealth() >= 40f, "as strong as the Mystery that raised them");
        craft.perform(p, level, d, 2f);
        h.assertTrue(RaisedDead.raisedBy(p).size() == 1, "a body rises only once");

        h.assertFalse(RaisedDead.mayTarget(z, p), "it never turns on its master");
        h.assertFalse(RaisedDead.mayTarget(z, villager), "nor on a passer-by");
        h.assertTrue(RaisedDead.mayTarget(z, skeleton), "but fights monsters");
        p.setLastHurtByMob(skeleton);
        RaisedDead.serve(level);
        h.assertTrue(z.getTarget() == skeleton, "and whoever fights its master");

        var rampant = RaisedDead.raise(level, new RaisedDead.Corpse(p.position(), level.getGameTime(), false,
                net.minecraft.network.chat.Component.literal("x")), p, 1f, true);
        h.assertTrue(rampant != null && RaisedDead.owner(rampant) == null, "a rampaging corpse answers to no one");
        h.assertTrue(RaisedDead.rampageChance(2f) == 0f && RaisedDead.rampageChance(0.5f) > 0.25f, "weak castings rampage");
        h.succeed();
    }

    private static void cobbledMonster(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var d = com.fatemagecraft.registry.ModAttachments.get(p);
        var level = h.getLevel();
        var craft = com.fatemagecraft.registry.ModMagecraft.COBBLE_THE_DEAD.get();
        p.getInventory().clearContent();
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.MAGUS_HEART.get()));
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.MAGUS_FINGER.get(), 6));
        p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE, 4));
        h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(3, 1, 3)).kill(level);
        h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(4, 1, 2)).kill(level);

        craft.perform(p, level, d, 2f);
        h.assertTrue(RaisedDead.raisedBy(p).isEmpty(), "only on a drawn circle");
        h.setBlock(new BlockPos(2, 1, 2), com.fatemagecraft.registry.ModBlocks.BONE_CHALK_CIRCLE.get().defaultBlockState());
        craft.perform(p, level, d, 2f);
        var raised = RaisedDead.raisedBy(p);
        h.assertTrue(raised.size() == 1, "the bodies are sewn into one that serves its maker");
        var m = raised.get(0);
        var parts = new com.fatemagecraft.necromancy.CobbledMonster.Parts(2, 1, 0, 1, 4, 4, 0);
        float mystery = 2f * DeathGround.mysteryFactor(level, com.fatemagecraft.eye.EyeRitual.circleUnder(p));   // the two deaths drench the ground a little
        h.assertTrue(Math.abs(m.getMaxHealth() - parts.health(mystery)) < 1e-2 && parts.health(2f) > 150, "a magus's heart and a human body make it hulk");
        h.assertTrue(m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == 4, "bones for a hide");
        h.assertTrue(m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE) > 1.2, "and it stands taller than a man");
        int fingers = 0;
        for (var s : p.getInventory()) if (s.is(com.fatemagecraft.registry.ModItems.MAGUS_FINGER.get())) fingers += s.getCount();
        h.assertTrue(fingers == 2, "four fingers are sewn in, the rest kept");

        h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(4, 1, 2)).kill(level);
        craft.perform(p, level, d, 2f);
        h.assertTrue(RaisedDead.raisedBy(p).size() == 1, "one body is not enough");
        h.succeed();
    }

    private static void psychoscopy(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var d = com.fatemagecraft.registry.ModAttachments.get(p);
        var level = h.getLevel();
        var near = com.fatemagecraft.necromancy.Psychoscopy.near(level, p.position()).size();

        var villager = h.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(4, 1, 2));
        var skeleton = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(6, 1, 2));
        villager.hurtServer(level, level.damageSources().mobAttack(skeleton), 1000f);
        var found = com.fatemagecraft.necromancy.Psychoscopy.near(level, p.position());
        h.assertTrue(found.size() == near + 1, "the death leaves its residual thoughts where it fell");
        var r = found.get(found.size() - 1);
        h.assertTrue(r.violent() && r.human() && r.killer().isPresent() && r.moment().contains("Skeleton"),
                "a murder: who died, and who killed them");
        h.assertTrue(com.fatemagecraft.necromancy.Psychoscopy.lifetime(true, true) > com.fatemagecraft.necromancy.Psychoscopy.lifetime(false, false),
                "the more violent the death, the longer it lingers");
        h.assertFalse(r.faded(level.getGameTime() + com.fatemagecraft.necromancy.Psychoscopy.lifetime(false, false)), "a murder outlasts a quiet death");
        h.assertTrue(r.faded(level.getGameTime() + com.fatemagecraft.necromancy.Psychoscopy.lifetime(true, true) + 1), "but it too fades");

        com.fatemagecraft.registry.ModMagecraft.PSYCHOSCOPY.get().perform(p, level, d, 1f);
        h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.NAUSEA), "synchronizing with a murder leaves a weak reader reeling");
        com.fatemagecraft.registry.ModMagecraft.ERASE_TRACES.get().perform(p, level, d, 1f);
        h.assertTrue(com.fatemagecraft.necromancy.Psychoscopy.near(level, p.position()).isEmpty(), "a fellow necromancer wipes them away");
        h.succeed();
    }

    private static int crests(net.minecraft.server.level.ServerPlayer p) {
        return p.getInventory().countItem(com.fatemagecraft.registry.ModItems.MAGIC_CREST.get());
    }

    private static void plunderCrest(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var d = com.fatemagecraft.registry.ModAttachments.get(p);
        var level = h.getLevel();
        var craft = com.fatemagecraft.registry.ModMagecraft.PLUNDER_CREST.get();
        p.getInventory().clearContent();

        craft.perform(p, level, d, 1f);
        h.assertTrue(crests(p) == 0, "no body, no crest");
        h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.ENFORCER.get(), new BlockPos(4, 1, 2)).kill(level);
        craft.perform(p, level, d, 1f);
        h.assertTrue(crests(p) == 1, "an Enforcer's crest is cut from its body");

        var victim = MysticCodeGameTests.magus(h, 3.5, 3.5);
        var vd = com.fatemagecraft.registry.ModAttachments.get(victim);
        vd.setCrest(new com.fatemagecraft.magus.MagicCrest(3, "Archibald", java.util.List.of(), 0));
        com.fatemagecraft.necromancy.CrestPlunder.rememberPlayer(level, victim);
        craft.perform(p, level, d, 1f);
        h.assertTrue(p.canHarmPlayer(victim), "the test arena allows harm between players");
        h.assertTrue(vd.crest().isEmpty() && crests(p) == 2, "a slain magus's crest is plundered from their body");
        craft.perform(p, level, d, 1f);
        h.assertTrue(crests(p) == 2, "a body gives up its crest once");
        h.succeed();
    }

    private static void ravenAndHeads(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 4.5, 4.5);
        var d = com.fatemagecraft.registry.ModAttachments.get(p);
        var level = h.getLevel();
        var skeleton = h.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(6, 1, 4));
        var cow = h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(4, 1, 6));
        h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(2, 1, 4)).kill(level);
        com.fatemagecraft.registry.ModMagecraft.RAISE_CORPSE.get().perform(p, level, d, 2f);
        var mine = RaisedDead.raisedBy(p).get(0);
        float sk = skeleton.getHealth(), cw = cow.getHealth(), mn = mine.getHealth();

        com.fatemagecraft.registry.ModMagecraft.QUOTH_THE_RAVEN.get().perform(p, level, d, 1f);
        h.assertTrue(skeleton.getHealth() < sk, "the raven's caw topples the skeletal");
        h.assertTrue(cow.getHealth() == cw && mine.getHealth() == mn, "but spares the living and the caster's own dead");

        p.getInventory().clearContent();
        var src = level.damageSources().indirectMagic(p, p);
        h.assertTrue(com.fatemagecraft.necromancy.SpiritCrafts.head(p) == null, "no head, nothing to send");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.SHRUNKEN_HEAD.get()));
        h.assertFalse(com.fatemagecraft.necromancy.SpiritCrafts.blindfolded(com.fatemagecraft.necromancy.SpiritCrafts.head(p)), "a plain head bites");
        com.fatemagecraft.necromancy.SpiritCrafts.bite(p, cow, src, 1f);
        h.assertTrue(cow.hasEffect(com.fatemagecraft.registry.ModEffects.MISFORTUNE) && cow.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "bite and curse");
        h.assertTrue(p.getMainHandItem().is(com.fatemagecraft.registry.ModItems.SHRUNKEN_HEAD.get()), "and the head comes back");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.BLINDFOLDED_HEAD.get()));
        h.assertTrue(com.fatemagecraft.necromancy.SpiritCrafts.blindfolded(com.fatemagecraft.necromancy.SpiritCrafts.head(p)), "a blindfolded head lets out spirits instead");
        com.fatemagecraft.necromancy.SpiritCrafts.spirits(p, skeleton, src, 1f);
        h.assertTrue(skeleton.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "cursed spirits weaken what they wash over");
        h.succeed();
    }
}
