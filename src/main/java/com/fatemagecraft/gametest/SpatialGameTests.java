package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.Isolation;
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
        TESTS.register("spatial_isolate_field", () -> TestArena.arena(SpatialGameTests::isolateField));
        TESTS.register("spatial_isolate_owner", () -> TestArena.arena(SpatialGameTests::isolateOwner));
        TESTS.register("spatial_isolation_cage", () -> TestArena.arena(SpatialGameTests::isolationCage));
        TESTS.register("spatial_isolation_cut", () -> TestArena.arena(SpatialGameTests::isolationCut));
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

    // ---- step 2: barriers isolated from space ----

    /** A raised ISOLATE field on a runestone owned by {@code owner}; the test continues once it joins the registry. */
    private static BoundedFieldBlockEntity isolateField(GameTestHelper h, net.minecraft.server.level.ServerPlayer owner) {
        h.setBlock(new BlockPos(8, 1, 8), com.fatemagecraft.registry.ModBlocks.BOUNDED_FIELD_STONE.get().defaultBlockState()
                .setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE, com.fatemagecraft.field.BoundedFieldMode.ISOLATE));
        var be = (BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(8, 1, 8)));
        be.claim(owner);
        be.setPrana(200);
        h.assertTrue(be.isPowered(), "the field is raised");
        return be;
    }

    /** A mob inside an ISOLATE field cannot walk out, one outside cannot walk in, and a projectile cannot fly through. */
    private static void isolateField(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var be = isolateField(h, p);
        Vec3 c = be.center();
        Vec3 in = new Vec3(c.x + be.radius() - 1, c.y - 0.5, c.z), out = new Vec3(c.x + be.radius() + 1, c.y - 0.5, c.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!Isolation.barriers(h.getLevel()).isEmpty(), "the field joins the registry"))
                .thenExecute(() -> {
                    var inner = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
                    inner.snapTo(in.x, in.y, in.z, 0, 0);
                    inner.snapTo(out.x, out.y, out.z, 0, 0);   // it walks out
                    h.assertTrue(Isolation.hold(inner, in) && inner.position().distanceTo(in) < 1e-3, "turned back inside");
                    var outer = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
                    outer.snapTo(in.x, in.y, in.z, 0, 0);   // it walks in
                    h.assertTrue(Isolation.hold(outer, out) && outer.position().distanceTo(out) < 1e-3, "turned back outside");
                    h.assertTrue(!Isolation.hold(inner, in.add(-1, 0, 0)), "but it moves freely within");
                    float hp = inner.getHealth();
                    inner.hurtServer(h.getLevel(), h.getLevel().damageSources().mobAttack(outer), 4f);
                    h.assertTrue(inner.getHealth() == hp, "no blow lands across it");

                    var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(h.getLevel(), out.x, out.y + 1, out.z,
                            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
                    arrow.setDeltaMovement(-1.5, 0, 0);
                    h.getLevel().addFreshEntity(arrow);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getLevel().getEntities(EntityTypes.ARROW, new net.minecraft.world.phys.AABB(c, c).inflate(16), a -> true).isEmpty(),
                        "the arrow is stopped at the boundary"))
                .thenSucceed();
    }

    /** The field's owner passes through it both ways. */
    private static void isolateOwner(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var be = isolateField(h, p);
        Vec3 c = be.center();
        Vec3 in = new Vec3(c.x + be.radius() - 1, c.y - 0.5, c.z), out = new Vec3(c.x + be.radius() + 1, c.y - 0.5, c.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!Isolation.barriers(h.getLevel()).isEmpty(), "the field joins the registry"))
                .thenExecute(() -> {
                    p.snapTo(out.x, out.y, out.z, 0, 0);
                    h.assertTrue(!Isolation.hold(p, in) && p.position().distanceTo(out) < 1e-3, "the owner walks out");
                    p.snapTo(in.x, in.y, in.z, 0, 0);
                    h.assertTrue(!Isolation.hold(p, out) && p.position().distanceTo(in) < 1e-3, "and back in");
                    var other = MysticCodeGameTests.magus(h, 1.5, 1.5);
                    other.snapTo(in.x, in.y, in.z, 0, 0);
                    h.assertTrue(Isolation.hold(other, out), "another player is turned back");
                })
                .thenSucceed();
    }

    /** The cast cage holds its target and no blow from outside reaches it; it fades in time. */
    private static void isolationCage(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        var pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 6));
        aimAt(p, pig);
        ModMagecraft.SPATIAL_ISOLATION.get().perform(p, level, ModAttachments.get(p), 1f);
        h.assertTrue(Isolation.caged(pig), "the pig is shut in");

        Vec3 at = pig.position(), away = at.add(0, 0, Isolation.CAGE_RADIUS + 1);
        pig.snapTo(away.x, away.y, away.z, 0, 0);
        h.assertTrue(Isolation.hold(pig, at) && pig.position().distanceTo(at) < 1e-3, "it cannot leave");

        var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(6, 1, 6));
        float hp = pig.getHealth();
        pig.hurtServer(level, level.damageSources().mobAttack(zombie), 4f);
        h.assertTrue(pig.getHealth() == hp, "a blow from outside does not reach it");
        h.assertTrue(!Isolation.hold(zombie, zombie.position().add(0.5, 0, 0)), "outside, the world moves on");
        h.succeed();
    }

    /** Death Perception cuts the cage with a blow across it, and the caster feels it. */
    private static void isolationCut(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        var pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 6));
        Isolation.cage(level, pig, p);   // aiming is covered by spatial_isolation_cage
        h.assertTrue(Isolation.caged(pig), "the pig is shut in");

        var shiki = MysticCodeGameTests.magus(h, 1.5, 10.5);
        float pigHp = pig.getHealth();
        pig.hurtServer(level, level.damageSources().playerAttack(shiki), 1f);
        h.assertTrue(pig.getHealth() == pigHp && Isolation.caged(pig), "without the eyes, the blow does not cross");

        aimAt(shiki, pig);
        com.fatemagecraft.eye.EyeService.setEye(shiki, com.fatemagecraft.eye.EyeService.eyeItem(com.fatemagecraft.eye.MysticEyeType.DEATH_PERCEPTION,
                com.fatemagecraft.eye.EyeBond.NONE.attunedTo(shiki.getUUID())));
        com.fatemagecraft.eye.EyeService.toggle(shiki);
        h.assertTrue(com.fatemagecraft.eye.EyeService.open(shiki) == com.fatemagecraft.eye.MysticEyeType.DEATH_PERCEPTION, "the eyes are open");
        float hp = p.getHealth();
        pig.hurtServer(level, level.damageSources().playerAttack(shiki), 1f);
        h.assertTrue(!Isolation.caged(pig), "the barrier is cut down");
        h.assertTrue(pig.getHealth() < pigHp, "and the blow goes through");
        h.assertTrue(Math.abs(hp - p.getHealth() - Isolation.PAIN) < 1e-3f, "the caster suffers pain, took " + (hp - p.getHealth()));
        h.succeed();
    }

    private static void aimAt(net.minecraft.server.level.ServerPlayer p, net.minecraft.world.entity.Entity e) {
        Vec3 d = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        p.setYHeadRot(p.getYRot());   // the view follows the head, which a fresh mock player turns at random
        p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }
}
