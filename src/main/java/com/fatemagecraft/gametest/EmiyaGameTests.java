package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.emiya.Avalon;
import com.fatemagecraft.emiya.Heartless;
import com.fatemagecraft.emiya.TimeAlter;
import com.fatemagecraft.emiya.TimeField;
import com.fatemagecraft.magecraft.CastContext;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.mysticcode.ThompsonContenderItem;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModEffects;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for the Emiya family's Time Alteration and Avalon, each bound to a test_instance JSON. */
@SuppressWarnings("removal")
public final class EmiyaGameTests {
    private EmiyaGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("time_alter_accel", () -> TestArena.arena(EmiyaGameTests::accel));
        TESTS.register("time_alter_stagnate", () -> TestArena.arena(EmiyaGameTests::stagnate));
        TESTS.register("time_alter_avalon", () -> TestArena.arena(EmiyaGameTests::avalon));
        TESTS.register("time_alter_contender", () -> TestArena.arena(EmiyaGameTests::contender));
        TESTS.register("time_alter_norikata", () -> TestArena.arena(EmiyaGameTests::norikata));
        TESTS.register("time_alter_heartless", () -> TestArena.arena(EmiyaGameTests::heartless));
        TESTS.register("time_alter_field", () -> TestArena.arena(EmiyaGameTests::field));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    private static float cost(Magecraft m, ServerPlayer p) {
        return m.castCost(new CastContext.Preview(p, ModAttachments.get(p), AriaTier.SINGLE_ACTION));
    }

    /** Double Accel doubles speed and swing; release brings the World's correction, worse the longer it ran. */
    private static void accel(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        double walk = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var craft = ModMagecraft.DOUBLE_ACCEL.get();
        h.assertTrue(cost(craft, p) > 0, "raising the field costs prana");
        craft.perform(p, h.getLevel(), d, 1f);
        h.assertTrue(TimeAlter.speed(p) == 2, "double accel");
        h.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) - walk * 2) < 1e-6, "moves twice as fast: " + p.getAttributeValue(Attributes.MOVEMENT_SPEED));
        h.assertTrue(cost(craft, p) == 0f, "Release alter costs nothing");
        float hp = p.getHealth();
        h.runAfterDelay(40, () -> {
            craft.perform(p, h.getLevel(), d, 1f);   // Release alter
            h.assertFalse(TimeAlter.altered(p), "released");
            TimeAlter.Events.flush();
            float lost = hp - p.getHealth();
            h.assertTrue(lost >= 2.5f && lost <= 3.5f, "two seconds of double accel cost about 3 health: " + lost);
            h.assertTrue(p.hasEffect(MobEffects.SLOWNESS) && p.hasEffect(MobEffects.WEAKNESS), "the fractures still hurt");
            h.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) < walk, "and slow the body after");
            h.assertTrue(TimeAlter.backlashPerSecond(4) > TimeAlter.backlashPerSecond(3) && TimeAlter.backlashPerSecond(3) > TimeAlter.backlashPerSecond(2),
                    "each degree costs more");
            TimeAlter.alter(p, 4, 1f);
            h.assertTrue(TimeAlter.speed(p) == 4 && p.getAttributeValue(Attributes.MOVEMENT_SPEED) > walk * 2, "square accel");
            h.succeed();
        });
    }

    /** Stagnate: nothing beyond a few blocks can find the magus; night-bright eyes; a lighter correction. */
    private static void stagnate(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var far = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(10, 1, 1));
        var near = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 1, 1));
        h.assertFalse(TimeAlter.unsensed(far, p), "before, the far zombie can find the magus");
        ModMagecraft.TRIPLE_STAGNATE.get().perform(p, h.getLevel(), d, 1f);
        h.assertTrue(p.hasEffect(ModEffects.TIME_STAGNATE) && p.hasEffect(MobEffects.NIGHT_VISION), "stagnated, the eyes take in three times the light");
        h.assertTrue(TimeAlter.unsensed(far, p), "a zombie 8 blocks off loses the heartbeat");
        h.assertFalse(TimeAlter.unsensed(near, p), "one at arm's length still finds it");
        p.setAirSupply(0);
        p.tickCount = 1;
        ModEffects.TIME_STAGNATE.value().applyEffectTick(h.getLevel(), p, 0);
        h.assertTrue(p.getAirSupply() == 1, "breath lasts three times as long");
        float hp = p.getHealth();
        h.runAfterDelay(40, () -> {
            ModMagecraft.TRIPLE_STAGNATE.get().perform(p, h.getLevel(), d, 1f);   // Release alter
            TimeAlter.Events.flush();
            float lost = hp - p.getHealth();
            h.assertTrue(lost > 0.5f && lost < 1.5f, "the blood speeds back up: " + lost);
            h.assertFalse(p.hasEffect(MobEffects.NIGHT_VISION), "the eyes are back to normal");
            h.succeed();
        });
    }

    /** Avalon sealed in the body: the correction cannot kill, at a price in Od; a killing blow is undone once. */
    private static void avalon(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        h.assertTrue(Avalon.seal(p) && Avalon.sealed(p), "sealed inside the body");
        h.assertFalse(Avalon.seal(p), "there is room for one");
        p.setHealth(4f);
        TimeAlter.alter(p, 4, 1f);
        float od = d.od();
        h.runAfterDelay(40, () -> {
            TimeAlter.release(p);
            TimeAlter.Events.flush();
            h.assertTrue(p.isAlive() && p.getHealth() >= 1f, "square accel's correction does not kill: " + p.getHealth());
            h.assertTrue(d.od() < od, "Avalon burnt Od to mend it");
            h.assertTrue(p.hasEffect(MobEffects.REGENERATION) && p.hasEffect(MobEffects.SLOWNESS), "healed, the pain stays");
            d.setOd(d.odMax());
            p.damageCooldownTime = 0;
            p.hurtServer(h.getLevel(), p.damageSources().magic(), 100f);
            h.assertTrue(p.isAlive(), "revived seconds before death");
            d.setOd(0);
            p.damageCooldownTime = 0;
            p.hurtServer(h.getLevel(), p.damageSources().magic(), 100f);
            h.assertTrue(p.isDeadOrDying() && !Avalon.sealed(p), "with nothing to burn it cannot, and leaves the body");
            h.succeed();
        });
    }

    /** Under Time Alter the Contender breaks open and reloads at the body's speed; one record teaches all. */
    private static void contender(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        h.assertTrue(ThompsonContenderItem.reloadTicks(p) == 20, "a normal reload");
        TimeAlter.alter(p, 2, 1f);
        h.assertTrue(ThompsonContenderItem.reloadTicks(p) == 10, "twice as fast under Double Accel");
        TimeAlter.alter(p, 4, 1f);
        h.assertTrue(ThompsonContenderItem.reloadTicks(p) == 5, "four times under Square Accel");
        h.assertTrue(TimeAlter.all().size() == 4 && TimeAlter.all().stream().allMatch(Magecraft::chantable), "four chantable degrees");
        h.succeed();
    }

    /** Norikata's jar: Innate Time Control through his circuits, the degree chosen, paid in prana. */
    private static void norikata(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        MagusData d = ModAttachments.get(p);
        var jar = new net.minecraft.world.item.ItemStack(com.fatemagecraft.registry.ModItems.NORIKATA_REMAINS.get());
        h.assertTrue(com.fatemagecraft.emiya.NorikataRemainsItem.degree(jar) == ModMagecraft.DOUBLE_ACCEL.get(), "Double Accel first");
        h.assertFalse(d.knows(ModMagecraft.DOUBLE_ACCEL.getId()), "the holder never learnt it");
        float od = d.od() + d.mana();
        h.assertTrue(com.fatemagecraft.emiya.NorikataRemainsItem.work(p, jar) && TimeAlter.speed(p) == 2, "accelerated through his circuits");
        h.assertTrue(d.od() + d.mana() < od, "paid in the holder's prana");
        h.assertTrue(com.fatemagecraft.emiya.NorikataRemainsItem.work(p, jar) && !TimeAlter.altered(p), "used again: Release alter");
        d.setOd(0); d.setMana(0);
        h.assertFalse(com.fatemagecraft.emiya.NorikataRemainsItem.work(p, jar), "no prana, no field");
        h.succeed();
    }

    /** Norikata's field: only one who knows the craft raises it on a circle; Stagnate stops growth and age, Accel hastens the young. */
    private static void field(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        BlockPos at = new BlockPos(1, 1, 1);   // where the magus stands, for the ritual
        h.setBlock(at, com.fatemagecraft.registry.ModBlocks.RITUAL_CIRCLE.get().defaultBlockState()
                .setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE, com.fatemagecraft.field.BoundedFieldMode.TIME_STAGNATE));
        var be = (com.fatemagecraft.field.BoundedFieldBlockEntity) level.getBlockEntity(h.absolutePos(at));
        be.claim(p);
        be.setPrana(400);
        h.assertFalse(TimeField.canRaise(be, p), "only one who knows Time Alteration raises it");
        ModAttachments.get(p).learn(ModMagecraft.DOUBLE_ACCEL.getId());
        h.assertTrue(TimeField.canRaise(be, p), "the family's craft, on a circle");
        for (int i = 0; i < com.fatemagecraft.field.FieldAnchor.RITUAL_SECONDS; i++) be.second(level);
        h.assertTrue(be.isPowered(), "worked into the land by ritual");

        BlockPos crop = h.absolutePos(new BlockPos(4, 1, 2));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(TimeField.stagnated(level, crop), "the circle joins the field registry on its first tick"))
                .thenExecute(() -> {
                    var grow = net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre(
                            level, crop, net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState()));
                    h.assertTrue(grow.getResult() == net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre.Result.DO_NOT_GROW, "the hundred flowers: nothing grows");
                    var calf = h.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 3));
                    calf.setAge(-2400);
                    var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(5, 1, 1));
                    be.second(level);
                    h.assertTrue(calf.getAge() <= -2400, "the young do not grow up: " + calf.getAge());
                    h.assertTrue(zombie.hasEffect(MobEffects.SLOWNESS) && !p.hasEffect(MobEffects.SLOWNESS), "intruders crawl, the owner does not");

                    level.setBlock(be.getBlockPos(), be.getBlockState().setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE,
                            com.fatemagecraft.field.BoundedFieldMode.TIME_ACCEL), 3);
                    h.assertFalse(TimeField.stagnated(level, crop), "Accel lets things grow");
                    int age = calf.getAge();
                    be.second(level);
                    h.assertTrue(calf.getAge() >= age + 20, "the young grow twice as fast: " + age + " -> " + calf.getAge());
                    h.assertTrue(TimeField.ticksPerSecond(level, 16) > 90, "a second of random ticks over the circle: " + TimeField.ticksPerSecond(level, 16));
                })
                .thenSucceed();
    }

    /** Heartless: his eyes steal sight; he Double-Accels with the jar; slain, he leaves it, once a world. */
    private static void heartless(GameTestHelper h) {
        ServerPlayer p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        var overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.HEARTLESS_SLAIN, false);
        var doc = h.spawn(com.fatemagecraft.registry.ModEntities.HEARTLESS.get(), new BlockPos(4, 1, 1));
        doc.stealSight(p);
        h.assertTrue(p.hasEffect(MobEffects.BLINDNESS), "the Fairies' eyes take the magus's sight");
        TimeAlter.alter(doc, 2, 1f);
        h.assertTrue(TimeAlter.speed(doc) == 2, "Norikata's circuits accelerate him too");
        doc.hurtServer(level, p.damageSources().playerAttack(p), 1000f);
        h.assertTrue(Heartless.slain(level), "slain");
        h.succeedWhen(() -> {
            h.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(12),
                    e -> e.getItem().is(com.fatemagecraft.registry.ModItems.NORIKATA_REMAINS.get())).isEmpty(), "he leaves the jar");
            Heartless.maybeIn(level, h.absolutePos(new BlockPos(1, 1, 4)));
            h.assertTrue(level.getEntitiesOfClass(Heartless.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(12)).isEmpty(), "and is never found again");
            overworld.setData(ModAttachments.HEARTLESS_SLAIN, false);
        });
    }
}
