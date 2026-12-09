package com.fatemagecraft.gametest;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.field.BoundedFieldBlockEntity;
import com.fatemagecraft.field.Displacement;
import com.fatemagecraft.field.Isolation;
import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.craft.DisplacementCrafts;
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
        TESTS.register("spatial_shape_replacement", () -> TestArena.arena(SpatialGameTests::shapeReplacement));
        TESTS.register("spatial_door_displacement", () -> TestArena.arena(SpatialGameTests::doorDisplacement));
        TESTS.register("spatial_projectile_displacement", () -> TestArena.arena(SpatialGameTests::projectileDisplacement));
        TESTS.register("spatial_displace_field", () -> TestArena.arena(SpatialGameTests::displaceField));
        TESTS.register("spatial_ainsworth_grimoire", () -> TestArena.arena(SpatialGameTests::ainsworthGrimoire));
        TESTS.register("spatial_transfer_own", () -> TestArena.arena(SpatialGameTests::transferOwn));
        TESTS.register("spatial_transfer_refused", () -> TestArena.arena(SpatialGameTests::transferRefused));
        TESTS.register("spatial_alteration_turn", () -> TestArena.arena(SpatialGameTests::alterationTurn));
        TESTS.register("spatial_alteration_guest", () -> TestArena.arena(SpatialGameTests::alterationGuest));
        TESTS.register("spatial_hounouden_becomes", () -> TestArena.arena(SpatialGameTests::hounoudenBecomes));
        TESTS.register("spatial_hounouden_transfer", () -> TestArena.arena(SpatialGameTests::hounoudenTransfer));
        TESTS.register("spatial_hounouden_shuku", () -> TestArena.arena(SpatialGameTests::hounoudenShuku));
        TESTS.register("spatial_hounouden_omniscience", () -> TestArena.arena(SpatialGameTests::hounoudenOmniscience));
        TESTS.register("spatial_hounouden_pain", () -> TestArena.arena(SpatialGameTests::hounoudenPain));
        TESTS.register("spatial_ogawa_apartment", () -> TestArena.arena(SpatialGameTests::ogawaApartment));
        TESTS.register("spatial_araya_rokudou", () -> TestArena.arena(SpatialGameTests::arayaRokudou));
        TESTS.register("spatial_araya_spare_bodies", () -> TestArena.arena(SpatialGameTests::arayaSpareBodies));
        TESTS.register("spatial_araya_texts", () -> TestArena.arena(SpatialGameTests::arayaTexts));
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

    // ---- step 3: Displacement ----

    /** Shape Replacement swaps a tool's shape and wears it, the fourth swap ruins it; blocks fall down their ladder. */
    private static void shapeReplacement(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
        ModMagecraft.SHAPE_REPLACEMENT.get().perform(p, level, ModAttachments.get(p), 1f);
        var held = p.getMainHandItem();
        h.assertTrue(held.is(net.minecraft.world.item.Items.IRON_AXE), "the pickaxe becomes an axe, got " + held);
        h.assertTrue(held.getDamageValue() > 0, "and is worn by the swap");
        int worn = held.getDamageValue();
        h.assertTrue(DisplacementCrafts.ShapeReplacement.swapTool(p, level) && p.getMainHandItem().getDamageValue() > worn,
                "each swap wears it further");
        DisplacementCrafts.ShapeReplacement.swapTool(p, level);
        h.assertTrue(p.getMainHandItem().isDamageableItem(), "three swaps leave a worn tool");
        DisplacementCrafts.ShapeReplacement.swapTool(p, level);
        h.assertTrue(p.getMainHandItem().is(net.minecraft.world.item.Items.IRON_NUGGET), "the fourth leaves warped scrap, got " + p.getMainHandItem());
        h.assertTrue(!DisplacementCrafts.ShapeReplacement.swapTool(p, level), "scrap has no other shape");

        BlockPos at = h.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
        var ladder = java.util.List.of(net.minecraft.world.level.block.Blocks.STONE_BRICK_STAIRS, net.minecraft.world.level.block.Blocks.STONE,
                net.minecraft.world.level.block.Blocks.STONE_STAIRS, net.minecraft.world.level.block.Blocks.COBBLESTONE,
                net.minecraft.world.level.block.Blocks.COBBLESTONE_STAIRS, net.minecraft.world.level.block.Blocks.GRAVEL);
        for (var b : ladder) {
            h.assertTrue(DisplacementCrafts.ShapeReplacement.swapBlock(p, level, at) && level.getBlockState(at).is(b),
                    "the block steps down to " + b + ", got " + level.getBlockState(at));
        }
        h.assertTrue(!DisplacementCrafts.ShapeReplacement.swapBlock(p, level, at), "gravel is the ruined end");
        h.succeed();
    }

    private static void door(GameTestHelper h, BlockPos lower) {
        var door = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true);
        h.setBlock(lower, door);
        h.setBlock(lower.above(), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
    }

    /** Two marked doors are linked: whoever walks into one steps out of the other, and is not sent straight back. */
    private static void doorDisplacement(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var level = h.getLevel();
        door(h, new BlockPos(4, 1, 4));
        door(h, new BlockPos(16, 1, 12));
        BlockPos a = h.absolutePos(new BlockPos(4, 1, 4)), b = h.absolutePos(new BlockPos(16, 1, 12));
        h.assertTrue(a.equals(Displacement.door(level, a.above())), "a door is known by its lower half");
        h.assertTrue(Displacement.markDoor(level, p, a) == Displacement.DoorResult.MARKED, "the first door is marked");
        h.assertTrue(Displacement.markDoor(level, p, b) == Displacement.DoorResult.LINKED, "the second is linked to it");

        var walker = MysticCodeGameTests.magus(h, 1.5, 1.5);
        h.assertTrue(!Displacement.throughDoor(walker), "away from the doors nothing happens");
        Vec3 in = Vec3.atBottomCenterOf(a);
        walker.snapTo(in.x, in.y, in.z, 0, 0);
        h.assertTrue(Displacement.throughDoor(walker) && walker.blockPosition().equals(b), "through one door, out of the other: " + walker.blockPosition());
        h.assertTrue(!Displacement.throughDoor(walker) && walker.blockPosition().equals(b), "and not straight back");
        walker.snapTo(walker.getX() + 2, walker.getY(), walker.getZ(), 0, 0);
        Displacement.throughDoor(walker);   // steps out
        Vec3 back = Vec3.atBottomCenterOf(b);
        walker.snapTo(back.x, back.y, back.z, 0, 0);
        h.assertTrue(Displacement.throughDoor(walker) && walker.blockPosition().equals(a), "the link runs both ways");
        h.succeed();
    }

    /** A projectile shot at a guarded caster is set behind its shooter and strikes them instead. */
    private static void projectileDisplacement(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 8.5, 2.5);
        var level = h.getLevel();
        ModMagecraft.PROJECTILE_DISPLACEMENT.get().perform(p, level, ModAttachments.get(p), 1f);
        h.assertTrue(Displacement.guarded(p), "the guard is up");
        var shooter = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(8, 1, 14));
        float hp = p.getHealth(), shooterHp = shooter.getHealth();
        var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, shooter,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        arrow.setPos(p.getX(), p.getY() + 1.2, p.getZ() + 3);
        arrow.setDeltaMovement(0, 0, -1.5);
        var probe = new net.minecraft.world.entity.projectile.arrow.Arrow(level, shooter,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        probe.setPos(arrow.position());
        probe.setDeltaMovement(arrow.getDeltaMovement());
        boolean turned = Displacement.turn(probe);
        h.assertTrue(turned && probe.getZ() > shooter.getZ() + 1 && probe.getDeltaMovement().z < 0,
                "it is set behind the shooter, flying at them: turned " + turned + " at " + probe.position() + " moving "
                        + probe.getDeltaMovement() + ", shooter " + shooter.position() + ", caster " + p.position());
        level.addFreshEntity(arrow);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(arrow.getOwner() == p && shooter.getHealth() < shooterHp,
                        "the arrow is set behind its shooter and strikes them"))
                .thenExecute(() -> h.assertTrue(p.getHealth() == hp, "the caster is untouched"))
                .thenSucceed();
    }

    /** An intruder entering a DISPLACE field is set out on the far side; the owner walks in. */
    private static void displaceField(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        h.setBlock(new BlockPos(12, 1, 12), com.fatemagecraft.registry.ModBlocks.BOUNDED_FIELD_STONE.get().defaultBlockState()
                .setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE, com.fatemagecraft.field.BoundedFieldMode.DISPLACE));
        var be = (BoundedFieldBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(12, 1, 12)));
        be.claim(p);
        be.setPrana(200);
        h.assertTrue(be.isPowered(), "the field is raised");
        Vec3 c = be.center();
        Vec3 in = new Vec3(c.x + be.radius() - 1, c.y - 0.5, c.z), out = new Vec3(c.x + be.radius() + 1, c.y - 0.5, c.z);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!com.fatemagecraft.field.FieldRegistry.fields(h.getLevel()).isEmpty(), "the field joins the registry"))
                .thenExecute(() -> {
                    var zombie = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
                    zombie.snapTo(in.x, in.y, in.z, 0, 0);   // it walks in from the east
                    h.assertTrue(Displacement.displace(zombie, out), "the intruder is displaced");
                    h.assertTrue(!be.contains(zombie.position()) && zombie.getX() < c.x - be.radius(),
                            "it comes out on the far (west) side, at " + zombie.position());
                    h.assertTrue(!Displacement.displace(zombie, zombie.position().add(-1, 0, 0)), "outside, it moves freely");
                    p.snapTo(in.x, in.y, in.z, 0, 0);
                    h.assertTrue(!Displacement.displace(p, out) && p.position().distanceTo(in) < 1e-3, "the owner walks in");
                })
                .thenSucceed();
    }

    /** The rare Ainsworth grimoire teaches both their crafts, which no ordinary grimoire table carries. */
    private static void ainsworthGrimoire(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var d = ModAttachments.get(p);
        var tome = Displacement.grimoire();
        var c = com.fatemagecraft.lineage.GrimoireItem.content(tome);
        h.assertTrue(c != null && c.ancient() && Displacement.AINSWORTH.equals(c.author()), "an ancient Ainsworth text");
        var item = (com.fatemagecraft.lineage.GrimoireItem) tome.getItem();
        for (int i = 1; i <= 20000 && !d.knows(ModMagecraft.DOOR_DISPLACEMENT.getId()); i++) {
            if (i % 400 == 0) d.setOd(d.odMax());
            item.onUseTick(h.getLevel(), p, tome, 72000 - i);
        }
        h.assertTrue(d.knows(ModMagecraft.DOOR_DISPLACEMENT.getId()) && d.knows(ModMagecraft.PROJECTILE_DISPLACEMENT.getId()),
                "it teaches the door and projectile crafts together");
        h.succeed();
    }

    // ---- step 4: Spatial Transportation and spatial alteration ----

    /** A Workshop core at {@code rel}; the test continues once it joins the registry. */
    private static com.fatemagecraft.field.WorkshopBlockEntity core(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, com.fatemagecraft.registry.ModBlocks.WORKSHOP_CORE.get());
        return (com.fatemagecraft.field.WorkshopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
    }

    private static void age(com.fatemagecraft.field.WorkshopBlockEntity w, int tier) {
        w.setAge(com.fatemagecraft.field.WorkshopBlockEntity.TIER_DAYS[tier] * com.fatemagecraft.field.WorkshopBlockEntity.DAY);
    }

    /** The owner of an established Workshop transfers to the spot they look at within it, and to no spot outside it. */
    private static void transferOwn(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 6.5, 8.5);
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(p, w);
            age(w, com.fatemagecraft.field.SpatialTransfer.TRANSFER_TIER);
            h.setBlock(new BlockPos(14, 0, 4), net.minecraft.world.level.block.Blocks.STONE);
            Vec3 top = h.absoluteVec(new Vec3(14.5, 1.0, 4.5));
            Vec3 d = top.subtract(p.getEyePosition());
            p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            p.setYHeadRot(p.getYRot());
            p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
            ModMagecraft.SPATIAL_TRANSPORTATION.get().perform(p, h.getLevel(), ModAttachments.get(p), 1f);
            h.assertTrue(p.blockPosition().equals(h.absolutePos(new BlockPos(14, 1, 4))), "transferred to the spot looked at: " + p.blockPosition());
            h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(p, h.absoluteVec(new Vec3(6.5, 1, 6.5)))
                    == com.fatemagecraft.field.SpatialTransfer.Refusal.COOLDOWN, "space must settle between transfers");
            h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(p, h.absoluteVec(new Vec3(4.5, 1, 23.5)))
                    == com.fatemagecraft.field.SpatialTransfer.Refusal.OUTSIDE, "no spot outside the Workshop");
        }).thenSucceed();
    }

    /** Refused outside any Workshop, in another magus's Workshop, and in one's own Workshop while it is too young. */
    private static void transferRefused(GameTestHelper h) {
        var a = MysticCodeGameTests.magus(h, 6.5, 8.5);
        var b = MysticCodeGameTests.magus(h, 2.5, 2.5);
        Vec3 to = h.absoluteVec(new Vec3(8.5, 1, 8.5));
        var no = com.fatemagecraft.field.SpatialTransfer.Refusal.NOT_TERRITORY;
        h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(a, to) == no, "refused outside any Workshop");
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(b, w);
            age(w, 3);
            com.fatemagecraft.field.WorkshopService.refresh(a);
            Vec3 at = a.position();
            h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(a, to) == no && a.position().equals(at),
                    "refused in another magus's Workshop, and not moved");
            age(w, 0);
            h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(b, to) == com.fatemagecraft.field.SpatialTransfer.Refusal.TOO_YOUNG,
                    "refused in one's own Workshop below the tier");
            age(w, com.fatemagecraft.field.SpatialTransfer.TRANSFER_TIER);
            h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(b, to) == null, "and allowed once it is established");
        }).thenSucceed();
    }

    /** Walks {@code p} inward along -x for {@code ticks} ticks; true if spatial alteration turned them. */
    private static boolean walkIn(net.minecraft.server.level.ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) {
            Vec3 from = p.position();
            p.snapTo(from.x - 0.05, from.y, from.z, p.getYRot(), 0);
            if (com.fatemagecraft.field.SpatialTransfer.step(p, from)) return true;
        }
        return false;
    }

    /** An intruder walking inward through an old Workshop is set back along their path, facing out. */
    private static void alterationTurn(GameTestHelper h) {
        var owner = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var intruder = MysticCodeGameTests.magus(h, 16.5, 4.5);
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(owner, w);
            age(w, com.fatemagecraft.field.SpatialTransfer.ALTER_TIER - 1);
            com.fatemagecraft.field.WorkshopService.refresh(intruder);
            h.assertTrue(com.fatemagecraft.field.WorkshopService.intruding(intruder) == w, "an intruder");
            h.assertTrue(!walkIn(intruder, com.fatemagecraft.field.SpatialTransfer.ALTER_TICKS + 1), "a younger Workshop does not alter its space");
            age(w, com.fatemagecraft.field.SpatialTransfer.ALTER_TIER);
            double x = intruder.getX();
            h.assertTrue(!walkIn(intruder, com.fatemagecraft.field.SpatialTransfer.ALTER_TICKS - 1), "not at once");
            double before = intruder.getX();
            h.assertTrue(walkIn(intruder, 1), "then turned around");
            h.assertTrue(Math.abs(intruder.getX() - (before - 0.05 + com.fatemagecraft.field.SpatialTransfer.TURN_BACK)) < 1e-3,
                    "set back along their path: " + x + " -> " + intruder.getX());
            Vec3 look = intruder.getViewVector(1f);
            h.assertTrue(look.x > 0.9, "facing out: " + look);
            h.assertTrue(!walkIn(owner, com.fatemagecraft.field.SpatialTransfer.ALTER_TICKS * 2), "the owner is never turned");
        }).thenSucceed();
    }

    /** An invited guest walks inward unhindered. */
    private static void alterationGuest(GameTestHelper h) {
        var owner = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var guest = MysticCodeGameTests.magus(h, 16.5, 4.5);
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(owner, w);
            age(w, 3);
            com.fatemagecraft.field.WorkshopService.invite(owner, guest, true);
            h.assertTrue(!walkIn(guest, com.fatemagecraft.field.SpatialTransfer.ALTER_TICKS * 2), "the guest is not turned");
        }).thenSucceed();
    }

    // ---- step 5: Hounouden Rokujyuyonshou ----

    /** A fresh Workshop that has seen 64 deaths, whatever its age. */
    private static void hounouden(net.minecraft.server.level.ServerPlayer owner, com.fatemagecraft.field.WorkshopBlockEntity w) {
        com.fatemagecraft.field.WorkshopService.claim(owner, w);
        w.setDeaths(com.fatemagecraft.field.Hounouden.DEATHS);
    }

    /** Deaths within a claimed Workshop are counted; the 64th makes it Hounouden and its owner is designated. */
    private static void hounoudenBecomes(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 6.5, 8.5);
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            com.fatemagecraft.field.WorkshopService.claim(p, w);
            h.assertTrue(!com.fatemagecraft.association.SealingDesignation.designated(p), "not designated before");
            var pig = h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(8, 1, 8));
            pig.kill(h.getLevel());
            h.assertTrue(w.deaths() == 1, "a death within is counted: " + w.deaths());
            w.setDeaths(com.fatemagecraft.field.Hounouden.DEATHS - 1);
            h.assertTrue(!w.hounouden(), "63 deaths are not enough");
            h.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(8, 1, 8)).kill(h.getLevel());
            h.assertTrue(w.hounouden(), "the 64th makes it Hounouden");
            h.assertTrue(com.fatemagecraft.association.SealingDesignation.designated(p), "and the owner is designated");
        }).thenSucceed();
    }

    /** In a Hounouden the owner transfers anywhere inside: no tier gate, no cooldown, and for less. */
    private static void hounoudenTransfer(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 6.5, 8.5);
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            hounouden(p, w);
            h.assertTrue(w.tier() < com.fatemagecraft.field.SpatialTransfer.TRANSFER_TIER, "a young Workshop");
            h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(p, h.absoluteVec(new Vec3(8.5, 1, 8.5))) == null, "transferred");
            h.assertTrue(com.fatemagecraft.field.SpatialTransfer.transfer(p, h.absoluteVec(new Vec3(12.5, 1, 4.5))) == null, "and again at once");
            h.assertTrue(p.blockPosition().equals(h.absolutePos(new BlockPos(12, 1, 4))), "standing there: " + p.blockPosition());
            var preview = new com.fatemagecraft.magecraft.CastContext.Preview(p, ModAttachments.get(p), AriaTier.values()[0]);
            h.assertTrue(ModMagecraft.SPATIAL_TRANSPORTATION.get().castCost(preview) == com.fatemagecraft.magecraft.craft.SpatialTransportation.HOUNOUDEN_COST,
                    "it costs less");
        }).thenSucceed();
    }

    /** Shuku crushes the aimed target's space inside one's Hounouden, and is refused anywhere else. */
    private static void hounoudenShuku(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 6.5, 8.5);
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            var level = h.getLevel();
            var z = h.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(6, 1, 13));
            aimAt(p, z);
            float hp = z.getHealth();
            ModMagecraft.SHUKU.get().perform(p, level, ModAttachments.get(p), 1f);
            h.assertTrue(z.getHealth() == hp, "refused outside any Workshop");
            com.fatemagecraft.field.WorkshopService.claim(p, w);
            aimAt(p, z);
            ModMagecraft.SHUKU.get().perform(p, level, ModAttachments.get(p), 1f);
            h.assertTrue(z.getHealth() == hp, "refused in a Workshop that is not Hounouden");
            w.setDeaths(com.fatemagecraft.field.Hounouden.DEATHS);
            ModMagecraft.SHUKU.get().perform(p, level, ModAttachments.get(p), 1f);
            h.assertTrue(Math.abs(hp - z.getHealth() - com.fatemagecraft.magecraft.craft.Shuku.DAMAGE) < 1e-3f, "space is crushed: " + (hp - z.getHealth()));
            var slow = z.getEffect(MobEffects.SLOWNESS);
            h.assertTrue(slow != null && slow.getAmplifier() == 4, "and it is held");
        }).thenSucceed();
    }

    /** The owner standing in their Hounouden learns at once who enters, and sees them. */
    private static void hounoudenOmniscience(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 6.5, 8.5);
        var x = MysticCodeGameTests.magus(h, 26.5, 4.5);
        var w = core(h, new BlockPos(4, 1, 4));
        h.startSequence().thenExecuteAfter(2, () -> {
            hounouden(p, w);
            h.assertTrue(com.fatemagecraft.field.Hounouden.sense(p, w).isEmpty(), "no one inside yet");
            Vec3 in = h.absoluteVec(new Vec3(12.5, 1, 4.5));
            x.snapTo(in.x, in.y, in.z, 0, 0);
            h.assertTrue(com.fatemagecraft.field.Hounouden.sense(p, w).contains(x), "the owner is told the intruder entered");
            h.assertTrue(x.hasEffect(MobEffects.GLOWING), "and sees where they are");
            h.assertTrue(com.fatemagecraft.field.Hounouden.sense(p, w).isEmpty(), "told once");
        }).thenSucceed();
    }

    /** A field of a Hounouden broken by another hurts its owner; the same field before it was Hounouden did not. */
    private static void hounoudenPain(GameTestHelper h) {
        var p = MysticCodeGameTests.magus(h, 6.5, 8.5);
        var other = MysticCodeGameTests.magus(h, 2.5, 2.5);
        var w = core(h, new BlockPos(4, 1, 4));
        BlockPos rel = new BlockPos(8, 1, 8);
        h.setBlock(rel, com.fatemagecraft.registry.ModBlocks.BOUNDED_FIELD_STONE.get().defaultBlockState()
                .setValue(com.fatemagecraft.field.BoundedFieldBlock.MODE, com.fatemagecraft.field.BoundedFieldMode.ALARM));
        h.startSequence().thenExecuteAfter(2, () -> {
            var level = h.getLevel();
            com.fatemagecraft.field.WorkshopService.claim(p, w);
            BlockPos at = h.absolutePos(rel);
            ((BoundedFieldBlockEntity) level.getBlockEntity(at)).claim(p);
            var state = level.getBlockState(at);
            float hp = p.getHealth();
            state.getBlock().playerWillDestroy(level, at, state, other);
            h.assertTrue(p.getHealth() == hp, "an ordinary Workshop's field is not the owner's body");
            w.setDeaths(com.fatemagecraft.field.Hounouden.DEATHS);
            state.getBlock().playerWillDestroy(level, at, state, other);
            h.assertTrue(Math.abs(hp - p.getHealth() - Isolation.PAIN) < 1e-3f, "the owner suffers pain from inside, took " + (hp - p.getHealth()));
        }).thenSucceed();
    }

    // ---- step 6: the Ogawa Apartment and Souren Araya ----

    /** Ten floors round a shaft, the puppet wing lived in and the far wing sealed, the sewer, and Araya's Hounouden on top. */
    private static void ogawaApartment(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 0, 2));
        var p = new com.fatemagecraft.field.places.OgawaApartmentPiece(level.getRandom(), o.getX(), o.getZ());
        p.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                new net.minecraft.world.level.levelgen.structure.BoundingBox(o.getX() - 64, level.getMinY(), o.getZ() - 64, o.getX() + 64, level.getMaxY(), o.getZ() + 64),
                net.minecraft.world.level.ChunkPos.containing(o), o);
        int c = com.fatemagecraft.field.places.OgawaApartmentPiece.C, story = com.fatemagecraft.field.places.OgawaApartmentPiece.STORY;
        int floors = 0;
        for (int s = 0; s < com.fatemagecraft.field.places.OgawaApartmentPiece.FLOORS; s++)
            if (!level.getBlockState(p.at(c - 3, s * story, c - 6)).isAir() && level.getBlockState(p.at(c - 3, s * story + 1, c - 6)).isAir()) floors++;
        h.assertTrue(floors == 10, "ten floors: " + floors);
        h.assertTrue(!level.getBlockState(p.at(c - 3, com.fatemagecraft.field.places.OgawaApartmentPiece.TOP, c - 6)).isAir(), "under a roof");
        h.assertTrue(level.getBlockState(p.at(c + 1, story * 5, c)).is(net.minecraft.world.level.block.Blocks.LADDER), "a shaft up the middle");
        int y = 3 * story + 1;
        h.assertTrue(level.getBlockState(p.at(c - 4, y, c)).isAir() && !level.getBlockState(p.at(c + 3, y, c)).isAir(),
                "the west wing's rooms open on the corridor, the far wing is sealed");
        h.assertTrue(level.getBlockState(p.at(c, com.fatemagecraft.field.places.OgawaApartmentPiece.SEWER, c - 4)).is(net.minecraft.world.level.block.Blocks.WATER)
                && level.getBlockState(p.at(c, com.fatemagecraft.field.places.OgawaApartmentPiece.SEWER + 1, c - 4)).isAir(), "a sewer runs beneath");
        h.assertTrue(level.getBlockEntity(p.core()) instanceof com.fatemagecraft.field.WorkshopBlockEntity w
                && com.fatemagecraft.field.SourenAraya.OWNER.equals(w.owner()) && w.hounouden(), "the Workshop is a Hounouden, Araya's");
        h.assertTrue(p.core().getY() - p.getBoundingBox().minY() == 9 * story + 1, "on the 10th floor");
        var box = new net.minecraft.world.phys.AABB(p.at(0, -8, 0)).inflate(60);
        var residents = level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, box,
                v -> com.fatemagecraft.field.SourenAraya.OWNER.toString().equals(com.fatemagecraft.matou.Puppets.of(v).master()));
        h.assertTrue(residents.size() == 8, "his Puppets live in the west wing: " + residents.size());
        var araya = level.getEntitiesOfClass(com.fatemagecraft.field.SourenAraya.class, box, e -> true);
        h.assertTrue(araya.size() == 1 && araya.get(0).spares() == com.fatemagecraft.field.SourenAraya.SPARES, "Araya waits, with his spare bodies");
        h.startSequence().thenExecuteAfter(2, () -> h.assertTrue(araya.get(0).hounouden(level) != null, "standing in his Hounouden")).thenSucceed();
    }

    private static com.fatemagecraft.field.SourenAraya araya(GameTestHelper h, BlockPos rel) {
        var a = h.spawnWithNoFreeWill(com.fatemagecraft.registry.ModEntities.SOUREN_ARAYA.get(), rel);
        a.setHome(h.absolutePos(rel));
        return a;
    }

    /** A player who closes in is held by Rokudou Kyoukai. */
    private static void arayaRokudou(GameTestHelper h) {
        var a = araya(h, new BlockPos(4, 1, 4));
        var p = MysticCodeGameTests.magus(h, 6.5, 6.5);
        var far = MysticCodeGameTests.magus(h, 4.5, 20.5);
        var level = h.getLevel();
        long now = level.getGameTime();
        a.spatialTick(level, now, far);
        h.assertTrue(a.rokudouLayers(now) == 0, "no field while his foe is far");
        a.spatialTick(level, now + 1, p);
        h.assertTrue(a.rokudouLayers(now + 1) == 3, "the three layers are raised");
        var slow = p.getEffect(MobEffects.SLOWNESS);
        h.assertTrue(slow != null && slow.getAmplifier() == 4, "the player is held in Stillness");
        h.assertTrue(!far.hasEffect(MobEffects.SLOWNESS), "not one outside it");
        h.succeed();
    }

    /** Killed, he wakes in a spare body at home while any remain; the last stays dead, and only it leaves his texts. */
    private static void arayaSpareBodies(GameTestHelper h) {
        var level = h.getLevel();
        var a = araya(h, new BlockPos(4, 1, 4));
        var box = new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(4, 1, 4))).inflate(16);
        for (int spares = com.fatemagecraft.field.SourenAraya.SPARES; spares >= 0; spares--) {
            h.assertTrue(a.spares() == spares, "spares left: " + a.spares());
            var dead = a;
            dead.kill(level);
            var alive = level.getEntitiesOfClass(com.fatemagecraft.field.SourenAraya.class, box, e -> e.isAlive());
            int texts = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box,
                    i -> i.getItem().is(com.fatemagecraft.registry.ModItems.GRIMOIRE.get())).size();
            if (spares > 0) {
                h.assertTrue(alive.size() == 1 && alive.get(0) != dead, "he returns in a spare body");
                h.assertTrue(texts == 0, "a spent body leaves nothing");
                a = alive.get(0);
            } else {
                h.assertTrue(alive.isEmpty(), "after the last he stays dead");
                h.assertTrue(texts == 3, "and leaves his texts: " + texts);
            }
        }
        h.succeed();
    }

    /** His texts teach Rokudou Kyoukai, the barrier isolated from space, and Shuku. */
    private static void arayaTexts(GameTestHelper h) {
        var level = h.getLevel();
        var a = araya(h, new BlockPos(4, 1, 4));
        a.setSpares(0);
        a.kill(level);
        var p = MysticCodeGameTests.magus(h, 1.5, 1.5);
        var d = ModAttachments.get(p);
        d.setOrigin(Origin.STAGNATION);
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(4, 1, 4))).inflate(8), i -> true);
        for (var drop : drops) {
            var tome = drop.getItem();
            var content = com.fatemagecraft.lineage.GrimoireItem.content(tome);
            h.assertTrue(content != null && com.fatemagecraft.field.SourenAraya.NAME.equals(content.author()), "written by Araya");
            var item = (com.fatemagecraft.lineage.GrimoireItem) tome.getItem();
            for (int i = 1; i <= 20000 && !d.knows(content.craft()); i++) {
                if (i % 400 == 0) d.setOd(d.odMax());
                item.onUseTick(level, p, tome, 72000 - i);
            }
        }
        h.assertTrue(d.knows(ModMagecraft.ROKUDOU_KYOUKAI.getId()) && d.knows(ModMagecraft.SPATIAL_ISOLATION.getId())
                && d.knows(ModMagecraft.SHUKU.getId()), "they teach his three crafts");
        h.succeed();
    }

    private static void aimAt(net.minecraft.server.level.ServerPlayer p, net.minecraft.world.entity.Entity e) {
        Vec3 d = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        p.setYHeadRot(p.getYRot());   // the view follows the head, which a fresh mock player turns at random
        p.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }
}
