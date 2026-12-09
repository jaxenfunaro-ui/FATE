package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.craft.RokudouKyoukai;
import com.fatemagecraft.magus.AriaTier;
import com.fatemagecraft.magus.Origin;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

/** In-game tests for Spatial magecraft, each bound to a test_instance JSON. */
public final class SpatialGameTests {
    private SpatialGameTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, FateMagecraft.MOD_ID);

    static {
        TESTS.register("spatial_rokudou_hold", () -> TestArena.arena(SpatialGameTests::rokudouHold));
        TESTS.register("spatial_rokudou_hidden", () -> TestArena.arena(SpatialGameTests::rokudouHidden));
        TESTS.register("spatial_rokudou_crumble", () -> TestArena.arena(SpatialGameTests::rokudouCrumble));
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** What enters the outer layer is held, and the field goes where the caster goes. */
    private static void rokudouHold(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        long now = level.getGameTime();
        ModMagecraft.ROKUDOU_KYOUKAI.get().perform(p, level, ModAttachments.get(p), 1f);
        h.assertTrue(RokudouKyoukai.layers(p, now) == 3, "three layers are raised");

        var walker = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 10));
        var far = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(14, 1, 1));
        RokudouKyoukai.tick(p, now + 1);
        h.assertTrue(!walker.hasEffect(MobEffects.SLOWNESS), "outside the outer layer nothing is held");

        Vec3 in = p.position().add(0, 0, RokudouKyoukai.RADII[2] - 0.5);
        walker.snapTo(in.x, in.y, in.z, 0, 0);   // it walks into the perimeter
        walker.setDeltaMovement(0, 0, -0.3);
        RokudouKyoukai.tick(p, now + 2);
        var slow = walker.getEffect(MobEffects.SLOWNESS);
        h.assertTrue(slow != null && slow.getAmplifier() == 4 && walker.getDeltaMovement().lengthSqr() == 0, "frozen in place");
        h.assertTrue(!p.hasEffect(MobEffects.SLOWNESS), "the caster is not");

        Vec3 by = far.position().add(-1, 0, 0);
        p.snapTo(by.x, by.y, by.z, 0, 0);   // the field is mobile
        RokudouKyoukai.tick(p, now + 3);
        h.assertTrue(far.hasEffect(MobEffects.SLOWNESS), "it moves with the caster, a weapon");
        h.succeed();
    }

    /** Nothing outside the field can fix its attention on the caster. */
    private static void rokudouHidden(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        var seeker = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 10));
        h.assertTrue(!BoundedFieldBlockEntity.concealed(level, p.position(), seeker.position()), "no field, no hiding");
        ModMagecraft.ROKUDOU_KYOUKAI.get().perform(p, level, ModAttachments.get(p), 1f);
        h.assertTrue(BoundedFieldBlockEntity.concealed(level, p.position(), seeker.position()), "the field hides his presence");
        seeker.setTarget(p);
        h.assertTrue(seeker.getTarget() == null, "a seeker outside cannot focus on the caster");
        h.assertTrue(!BoundedFieldBlockEntity.concealed(level, p.position().add(1, 0, 0), seeker.position()), "it hides only the caster");
        h.assertTrue(!BoundedFieldBlockEntity.concealed(level, p.position(), p.position().add(1, 0, 0)), "and not from one inside");
        h.succeed();
    }

    /** The layers fall one by one, the field takes time to recreate, and it answers only to Stillness. */
    private static void rokudouCrumble(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var d = ModAttachments.get(p);
        var level = h.getLevel();
        var craft = ModMagecraft.ROKUDOU_KYOUKAI.get();
        d.learn(craft.id());
        d.setOrigin(Origin.NOTHINGNESS);
        h.assertTrue(!AriaChant.start(p, craft, AriaTier.SINGLE_LINE), "another Origin cannot raise it");
        d.setOrigin(Origin.STAGNATION);
        h.assertTrue(AriaChant.start(p, craft, AriaTier.SINGLE_LINE), "Stillness can");
        d.clearAria();

        long t = level.getGameTime();
        int layer = RokudouKyoukai.LAYER_TICKS;
        h.assertTrue(RokudouKyoukai.raise(p, level, t), "raised");
        h.assertTrue(RokudouKyoukai.radius(p, t) == RokudouKyoukai.RADII[2], "out to the outer layer");
        h.assertTrue(RokudouKyoukai.layers(p, t + layer) == 2 && RokudouKyoukai.radius(p, t + layer) == RokudouKyoukai.RADII[1],
                "the outer layer crumbles first");
        h.assertTrue(RokudouKyoukai.layers(p, t + 2L * layer) == 1, "then the middle");
        h.assertTrue(RokudouKyoukai.layers(p, t + 3L * layer) == 0, "then it is gone");

        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(2, 1, 2));
        RokudouKyoukai.tick(p, t + 3L * layer);
        h.assertTrue(!zombie.hasEffect(MobEffects.SLOWNESS), "a fallen field holds nothing");

        long back = t + 3L * layer + RokudouKyoukai.RECAST_TICKS;
        h.assertTrue(!RokudouKyoukai.raise(p, level, t + layer), "it cannot be raised again while it stands");
        h.assertTrue(!RokudouKyoukai.raise(p, level, back - 1), "nor while it is being recreated");
        h.assertTrue(RokudouKyoukai.raise(p, level, back) && RokudouKyoukai.layers(p, back) == 3, "then it stands again");
        h.succeed();
    }
}
